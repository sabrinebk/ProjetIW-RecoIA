#!/usr/bin/env python3
"""Import a reproducible 15k-book UCSD Goodreads sample into RecoIA.

Expected files in this directory:
  goodreads/goodreads_books.json.gz
  goodreads/goodreads_book_authors.json.gz
  goodreads/goodreads_book_genres_initial.json.gz
  goodreads/book_id_map.csv
  goodreads/goodreads_interactions.csv

The Goodreads interaction CSV uses book_id_csv indexes. We translate them with
book_id_map.csv, then attach the resulting rows to the imported RecoIA book IDs.
Goodreads users are kept as negative synthetic student IDs; no fake RecoIA
accounts are created.
"""
import argparse, csv, gzip, json, os, sys
from pathlib import Path
import mysql.connector

ROOT = Path(__file__).resolve().parent
DATA = ROOT / "goodreads"

def read_json_gz(path):
    with gzip.open(path, "rt", encoding="utf-8") as stream:
        for line in stream:
            line = line.strip()
            if line:
                try:
                    yield json.loads(line)
                except json.JSONDecodeError:
                    continue

def load_author_names(path):
    names = {}
    for row in read_json_gz(path):
        if row.get("author_id") is not None:
            names[str(row["author_id"])] = row.get("name", "")
    return names

def load_genres(path, selected_ids):
    genres = {}
    for row in read_json_gz(path):
        bid = str(row.get("book_id", ""))
        if bid in selected_ids:
            values = row.get("genres") or {}
            if isinstance(values, dict):
                genres[bid] = ", ".join(name for name, count in sorted(values.items(), key=lambda x: -int(x[1] or 0))[:8])
    return genres

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--limit", type=int, default=15000, help="Maximum number of Goodreads books (default: 15000)")
    parser.add_argument("--max-interactions", type=int, default=250000, help="Maximum matching interaction rows to import")
    parser.add_argument("--db-host", default=os.getenv("DB_HOST", "localhost"))
    parser.add_argument("--db-port", type=int, default=int(os.getenv("DB_PORT", "3308")))
    parser.add_argument("--db-user", default=os.getenv("DB_USER", "recoia"))
    parser.add_argument("--db-password", default=os.getenv("DB_PASSWORD", "recoia"))
    args = parser.parse_args()
    required = ["goodreads_books.json.gz", "goodreads_book_authors.json.gz",
                "goodreads_book_genres_initial.json.gz", "book_id_map.csv",
                "goodreads_interactions.csv"]
    missing = [name for name in required if not (DATA / name).is_file()]
    if missing:
        sys.exit("Missing files in " + str(DATA) + ": " + ", ".join(missing))

    # The first column is the compact CSV index; the second is Goodreads book_id.
    index_to_goodreads = {}
    with (DATA / "book_id_map.csv").open("r", encoding="utf-8", newline="") as f:
        for row in csv.DictReader(f):
            idx, gid = row.get("book_id_csv"), row.get("book_id")
            if idx is not None and gid:
                index_to_goodreads[str(idx)] = str(gid)
                if len(index_to_goodreads) >= args.limit:
                    break
    selected = set(index_to_goodreads.values())
    if not selected:
        sys.exit("book_id_map.csv did not contain any book IDs.")

    print(f"Preparing metadata for {len(selected):,} books…")
    authors = load_author_names(DATA / "goodreads_book_authors.json.gz")
    genres = load_genres(DATA / "goodreads_book_genres_initial.json.gz", selected)
    metadata = {}
    for row in read_json_gz(DATA / "goodreads_books.json.gz"):
        gid = str(row.get("book_id", ""))
        if gid not in selected:
            continue
        author_list = row.get("authors") or []
        author_names = [authors.get(str(a.get("author_id", "")), "") for a in author_list if isinstance(a, dict)]
        author_names = [name for name in author_names if name]
        year = row.get("publication_year")
        try: year = int(year) if year else None
        except (ValueError, TypeError): year = None
        metadata[gid] = (
            "gr:" + gid, (row.get("title") or row.get("title_without_series") or "Untitled")[:500],
            ", ".join(author_names)[:1000], genres.get(gid, "")[:200],
            (row.get("description") or "")[:5000], year,
            row.get("image_url") or None, row.get("language_code") or None,
            float(row.get("average_rating") or 0), int(row.get("ratings_count") or 0)
        )
        if len(metadata) == len(selected):
            break
    print(f"Metadata found: {len(metadata):,}/{len(selected):,}")

    conn = mysql.connector.connect(host=args.db_host, port=args.db_port, user=args.db_user,
                                   password=args.db_password, database="recoia_catalog")
    cur = conn.cursor()
    sql = """INSERT INTO books(isbn,title,authors,categories,description,published_year,thumbnail_url,language,average_rating,ratings_count,active)
             VALUES(%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,TRUE)
             ON DUPLICATE KEY UPDATE title=VALUES(title),authors=VALUES(authors),categories=VALUES(categories),
             description=VALUES(description),published_year=VALUES(published_year),thumbnail_url=VALUES(thumbnail_url),
             language=VALUES(language),average_rating=VALUES(average_rating),ratings_count=VALUES(ratings_count),active=TRUE"""
    cur.executemany(sql, list(metadata.values()))
    conn.commit()
    cur.execute("SELECT id,isbn FROM books WHERE isbn LIKE 'gr:%'")
    db_ids = {isbn[3:]: int(book_id) for book_id, isbn in cur.fetchall()}
    cur.close(); conn.close()

    # Keep a bounded, repeatable subset of public shelf interactions. Negative IDs
    # distinguish anonymized Goodreads users from actual RecoIA accounts.
    conn = mysql.connector.connect(host=args.db_host, port=args.db_port, user=args.db_user,
                                   password=args.db_password, database="recoia_interactions")
    cur = conn.cursor()
    cur.execute("DELETE FROM interactions WHERE student_id <= -1000000000")
    conn.commit()
    insert_rows = []
    with (DATA / "goodreads_interactions.csv").open("r", encoding="utf-8", newline="") as f:
        for row in csv.DictReader(f):
            gid = index_to_goodreads.get(str(row.get("book_id", "")))
            db_book = db_ids.get(gid or "")
            if db_book is None:
                continue
            try:
                user_idx = int(row.get("user_id", "0"))
                rating = int(row.get("rating", "0") or 0)
                is_read = str(row.get("is_read", "0")) in ("1", "True", "true")
            except ValueError:
                continue
            synthetic_user = -1000000000 - user_idx
            if rating > 0:
                insert_rows.append((synthetic_user, db_book, "RATING", rating))
            elif is_read:
                insert_rows.append((synthetic_user, db_book, "VIEW", None))
            if len(insert_rows) >= args.max_interactions:
                break
    if insert_rows:
        cur.executemany("INSERT INTO interactions(student_id,book_id,type,rating) VALUES(%s,%s,%s,%s)", insert_rows)
        conn.commit()
    cur.close(); conn.close()
    print(f"Imported/updated books: {len(metadata):,}")
    print(f"Imported Goodreads interactions: {len(insert_rows):,}")
    print("Goodreads user IDs are anonymized synthetic IDs; they are not RecoIA login accounts.")

if __name__ == "__main__":
    main()
