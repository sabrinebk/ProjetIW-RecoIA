#!/usr/bin/env python3
"""Import Goodbooks-10k into RecoIA without creating fake login accounts.

The dataset's user IDs are stored as negative synthetic IDs in interactions.
Dataset rows use DATASET_RATING / DATASET_TO_READ, distinct from student actions.
"""
import argparse, csv, os, sys
from collections import defaultdict
from pathlib import Path
import mysql.connector

ROOT = Path(__file__).resolve().parent
DATA = ROOT / "goodbooks"
FILES = ("books.csv", "ratings.csv", "book_tags.csv", "tags.csv", "to_read.csv")

def rows(name):
    with (DATA / name).open("r", encoding="utf-8-sig", newline="") as f:
        yield from csv.DictReader(f)

def main():
    p = argparse.ArgumentParser()
    p.add_argument("--max-ratings", type=int, default=250_000,
                   help="Maximum historical ratings (0 = import all rows; default 1,000,000)")
    p.add_argument("--max-to-read", type=int, default=50_000,
                   help="Maximum to-read rows (0 = import all rows)")
    p.add_argument("--db-host", default=os.getenv("DB_HOST", "localhost"))
    p.add_argument("--db-port", type=int, default=int(os.getenv("DB_PORT", "3308")))
    p.add_argument("--db-user", default=os.getenv("DB_USER", "recoia"))
    p.add_argument("--db-password", default=os.getenv("DB_PASSWORD", "recoia"))
    args = p.parse_args()

    missing = [n for n in FILES if not (DATA / n).is_file()]
    if missing:
        sys.exit("Fichiers absents dans " + str(DATA) + " : " + ", ".join(missing))

    tag_names = {r["tag_id"]: r["tag_name"] for r in rows("tags.csv")}
    tags_by_goodreads_id = defaultdict(list)
    for r in rows("book_tags.csv"):
        gid, tid = r.get("goodreads_book_id"), r.get("tag_id")
        if gid and tid in tag_names and len(tags_by_goodreads_id[gid]) < 8:
            tags_by_goodreads_id[gid].append((int(r.get("count") or 0), tag_names[tid]))
    for gid in tags_by_goodreads_id:
        tags_by_goodreads_id[gid].sort(reverse=True)

    books = {}
    isbn_by_work = {}
    for r in rows("books.csv"):
        work = (r.get("work_id") or "").strip()
        gid = (r.get("goodreads_book_id") or "").strip()
        if not work or not gid:
            continue
        try:
            year = int(float(r.get("original_publication_year") or 0)) or None
        except (ValueError, TypeError):
            year = None
        raw_isbn = (r.get("isbn13") or r.get("isbn") or "").strip()
        key = raw_isbn if raw_isbn else "gb:" + work
        isbn_by_work[work] = key
        title = (r.get("title") or r.get("original_title") or "Untitled").strip()[:500]
        genres = ", ".join(name for _, name in tags_by_goodreads_id.get(gid, [])[:8])[:200]
        try: avg = float(r.get("average_rating") or 0)
        except ValueError: avg = 0.0
        try: count = int(float(r.get("ratings_count") or 0))
        except ValueError: count = 0
        books[work] = (key, title, (r.get("authors") or "")[:1000], genres,
                       None, year, r.get("image_url") or None,
                       r.get("language_code") or None, avg, count)

    print(f"Livres Goodbooks préparés : {len(books):,}")
    conn = mysql.connector.connect(host=args.db_host, port=args.db_port, user=args.db_user,
                                   password=args.db_password, database="recoia_catalog")
    cur = conn.cursor()
    book_sql = """INSERT INTO books
      (isbn,title,authors,categories,description,published_year,thumbnail_url,language,average_rating,ratings_count,active)
      VALUES (%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,TRUE)
      ON DUPLICATE KEY UPDATE title=VALUES(title),authors=VALUES(authors),
      categories=VALUES(categories),published_year=VALUES(published_year),
      thumbnail_url=COALESCE(NULLIF(VALUES(thumbnail_url),''),thumbnail_url),
      language=VALUES(language),average_rating=VALUES(average_rating),
      ratings_count=VALUES(ratings_count),active=TRUE"""
    cur.executemany(book_sql, list(books.values()))
    conn.commit()
    cur.execute("SELECT id,isbn FROM books WHERE isbn IS NOT NULL")
    db_by_isbn = {isbn: int(book_id) for book_id, isbn in cur.fetchall()}
    work_to_db = {work: db_by_isbn[isbn] for work, isbn in isbn_by_work.items() if isbn in db_by_isbn}
    cur.close()
    conn.close()

    conn = mysql.connector.connect(host=args.db_host, port=args.db_port, user=args.db_user,
                                   password=args.db_password, database="recoia_interactions")
    cur = conn.cursor()
    cur.execute("DELETE FROM interactions WHERE type IN ('DATASET_RATING','DATASET_TO_READ')")
    conn.commit()

    batch, total = [], 0
    def flush():
        nonlocal total, batch
        if batch:
            cur.executemany("INSERT INTO interactions(student_id,book_id,type,rating) VALUES(%s,%s,%s,%s)", batch)
            total += len(batch)
            conn.commit()
            batch = []

    for r in rows("ratings.csv"):
        work = str(r.get("book_id", "")).strip()
        book_id = work_to_db.get(work)
        if book_id is None: continue
        try:
            user_id, rating = int(r["user_id"]), int(r["rating"])
        except (ValueError, KeyError, TypeError):
            continue
        if not 1 <= rating <= 5: continue
        batch.append((-2_000_000_000 - user_id, book_id, "DATASET_RATING", rating))
        if len(batch) >= 5000:
            flush()
        if args.max_ratings and total + len(batch) >= args.max_ratings:
            break
    flush()
    ratings_imported = total

    batch, total = [], 0
    for r in rows("to_read.csv"):
        book_id = work_to_db.get(str(r.get("book_id", "")).strip())
        if book_id is None: continue
        try: user_id = int(r["user_id"])
        except (ValueError, KeyError, TypeError): continue
        batch.append((-2_000_000_000 - user_id, book_id, "DATASET_TO_READ", None))
        if len(batch) >= 5000:
            cur.executemany("INSERT INTO interactions(student_id,book_id,type,rating) VALUES(%s,%s,%s,%s)", batch)
            total += len(batch); conn.commit(); batch = []
        if args.max_to_read and total + len(batch) >= args.max_to_read:
            break
    if batch:
        cur.executemany("INSERT INTO interactions(student_id,book_id,type,rating) VALUES(%s,%s,%s,%s)", batch)
        total += len(batch); conn.commit()
    cur.close(); conn.close()

    print(f"Livres importés/mis à jour : {len(books):,}")
    print(f"Notes historiques importées : {ratings_imported:,}")
    print(f"Entrées 'to read' importées : {total:,}")
    print("Les IDs Goodbooks sont synthétiques et ne correspondent à aucun compte RecoIA.")

if __name__ == "__main__":
    main()
