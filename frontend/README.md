# RecoIA Frontend

Angular 19 standalone application styled with Tailwind CSS 3.4.

## Run
```bash
npm install
npm start
```
Open http://localhost:4200. Configure a local Angular proxy for `/api` to `http://localhost:8080` when running the dev server.

## Build
```bash
npm run build
```

## Main screens
Landing, login, student registration, catalogue/search, book details and rating, personalized recommendations with feedback, favorites, profile preferences, administrator dashboard, catalogue CRUD, CSV import, Google Books import, and AI reindex.

The Angular app only calls the API Gateway. It never connects directly to MySQL or individual business services.

See [the full architecture and data-flow documentation](../docs/FRONTEND-BACKEND-DATABASE.md).
