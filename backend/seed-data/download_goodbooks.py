#!/usr/bin/env python3
"""Download the five public Goodbooks-10k CSV files from the dataset repository."""
from pathlib import Path
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parent / "goodbooks"
BASE = "https://raw.githubusercontent.com/zygmuntz/goodbooks-10k/master/"
FILES = ("books.csv", "ratings.csv", "book_tags.csv", "tags.csv", "to_read.csv")

def main():
    ROOT.mkdir(parents=True, exist_ok=True)
    for name in FILES:
        target = ROOT / name
        if target.exists() and target.stat().st_size:
            print(f"Déjà présent : {name}")
            continue
        print(f"Téléchargement : {name}")
        request = Request(BASE + name, headers={"User-Agent": "RecoIA-Goodbooks-Importer/1.0"})
        with urlopen(request, timeout=90) as response, target.open("wb") as output:
            while True:
                chunk = response.read(1024 * 1024)
                if not chunk: break
                output.write(chunk)
        print(f"OK : {target.stat().st_size:,} octets")
if __name__ == "__main__":
    main()
