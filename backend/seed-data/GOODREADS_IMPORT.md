# UCSD Goodreads sample import

This importer adds up to **15,000 books** from the UCSD Book Graph and a bounded
sample of up to 250,000 matching shelf interactions. It uses only these files:

- `goodreads_books.json.gz`
- `goodreads_book_authors.json.gz`
- `book_id_map.csv`
- `goodreads_book_genres_initial.json.gz`
- `goodreads_interactions.csv`

Place the five files in `backend/seed-data/goodreads/`. The dataset is large;
the complete interactions CSV is several gigabytes, so the import scans it
until the requested number of matching rows is collected.

From PowerShell, in `backend`:

```powershell
py -3.12 -m pip install -r .\seed-data\requirements.txt
py -3.12 .\seed-data\import_goodreads.py --limit 15000 --max-interactions 250000
```

The script expects the local MySQL databases `recoia_catalog` and
`recoia_interactions` to exist and uses the same DB environment variables as
the services. It stores Goodreads book IDs in the existing `isbn` column as
`gr:<goodreads_id>`, so repeated imports update rather than duplicate those
books. Goodreads user IDs are anonymized synthetic negative IDs in the
interactions database; no user accounts are created for them.

**Dataset terms:** UCSD states that these datasets are for academic use only,
must not be redistributed or used commercially, and asks users to cite the
papers by Mengting Wan et al. See the UCSD Book Graph dataset page before
downloading or using the files: https://cseweb.ucsd.edu/~jmcauley/datasets/goodreads.html
