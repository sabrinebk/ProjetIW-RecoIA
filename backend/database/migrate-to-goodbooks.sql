-- Migration locale optionnelle UCSD Goodreads Book Graph -> Goodbooks-10k.
-- FAIRE UNE SAUVEGARDE DES CINQ BASES AVANT EXECUTION.
-- Supprime uniquement les lignes créées par l'ancien importeur UCSD :
-- livres identifiés par gr:<goodreads_book_id> et interactions synthétiques négatives.
DELETE FROM recoia_interactions.interactions
WHERE student_id <= -1000000000
   OR book_id IN (
      SELECT id FROM recoia_catalog.books WHERE isbn LIKE 'gr:%'
   );

DELETE FROM recoia_catalog.books
WHERE isbn LIKE 'gr:%';

-- Les nouvelles lignes Goodbooks utilisent gb:<work_id> et
-- DATASET_RATING / DATASET_TO_READ. Les comptes RecoIA et leurs actions
-- positives (favoris, notes, commentaires) ne sont pas supprimés.
