import { Component, OnInit, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { FormsModule } from '@angular/forms';
import { NgFor, NgIf } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Book } from '../models';

@Component({
  standalone: true,
  imports: [FormsModule, NgFor, NgIf, RouterLink],
  template: `
<section class="mx-auto max-w-[1440px] px-5 py-12 lg:px-10">
  <div class="flex flex-wrap items-end justify-between gap-5">
    <div><span class="text-xs font-bold uppercase tracking-[.2em] text-clay">La bibliothèque RecoIA</span><h1 class="serif mt-2 text-4xl font-bold text-cocoa">Explorer les livres</h1><p class="mt-2 muted">Trouvez votre prochaine lecture parmi le catalogue.</p></div>
    <span class="rounded-full bg-[#f3e6dd] px-4 py-2 text-sm font-bold text-wine">{{books().length}} livres trouvés</span>
  </div>
  <div class="mt-8 grid gap-3 rounded-2xl border border-[#efe5df] bg-white p-4 md:grid-cols-[1fr_220px_auto]">
    <input class="field" [(ngModel)]="query" (keyup.enter)="load()" placeholder="Titre, auteur, sujet…">
    <select class="field" [(ngModel)]="category"><option value="">Toutes les catégories</option><option *ngFor="let c of categories()" [value]="c">{{c}}</option></select>
    <button class="btn-primary" (click)="load()">Rechercher</button>
  </div>
  <p *ngIf="error()" class="mt-5 rounded-xl bg-red-50 p-3 text-sm text-red-700">{{error()}}</p>
  <div *ngIf="loading()" class="py-20 text-center muted">Chargement du catalogue…</div>
  <div class="mt-8 grid gap-5 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
    <article *ngFor="let b of books()" class="card overflow-hidden p-4 transition hover:-translate-y-1 hover:shadow-soft">
      <a [routerLink]="['/livre',b.id]"><img class="cover h-60 w-full rounded-2xl" [src]="b.thumbnailUrl||fallback" [alt]="b.title">
        <div class="pt-4"><span class="text-xs font-bold uppercase tracking-wider text-clay">{{b.categories||'À découvrir'}}</span><h3 class="serif mt-2 line-clamp-2 text-xl font-bold text-cocoa">{{b.title}}</h3><p class="mt-1 text-sm muted">{{b.authors||'Auteur non renseigné'}}</p><div class="mt-3 flex items-center justify-between text-sm"><span class="text-amber-600">★ {{b.averageRating||'—'}}</span><span class="muted">{{b.publishedYear||''}}</span></div></div>
      </a>
      <div class="mt-4 flex gap-2"><a [routerLink]="['/livre',b.id]" class="btn-soft flex-1 text-center text-sm">Voir le livre</a>
        <button class="rounded-xl border border-[#eee2da] px-3" [style.background]="isFavorite(b.id) ? '#f5e9e1' : null" [attr.aria-pressed]="isFavorite(b.id)" [disabled]="busy().has(b.id)" [title]="isFavorite(b.id)?'Retirer des favoris':'Ajouter aux favoris'" (click)="toggleFavorite(b)">{{isFavorite(b.id)?'♥':'♡'}}</button>
      </div>
    </article>
  </div>
  <div *ngIf="!loading()&&!books().length" class="card mt-8 p-12 text-center"><p class="serif text-2xl font-bold text-cocoa">Aucun livre trouvé</p><p class="mt-2 muted">Essayez un autre titre ou une autre catégorie.</p></div>
</section>`
})
export class CatalogPage implements OnInit {
  books = signal<Book[]>([]);
  categories = signal<string[]>([]);
  favoriteIds = signal<Set<number>>(new Set());
  busy = signal<Set<number>>(new Set());
  query = '';
  category = '';
  loading = signal(false);
  error = signal('');
  fallback = 'https://placehold.co/420x600/e9d9cd/592222?text=RecoIA';

  constructor(private api: ApiService, private auth: AuthService) {}
  ngOnInit() { this.load(); }

  private userId(): number | null {
    const rawId = this.auth.user()?.id ?? this.auth.user()?.userId;
    const id = Number(rawId);
    return Number.isSafeInteger(id) && id > 0 ? id : null;
  }

  load() {
    this.loading.set(true);
    this.error.set('');
    this.api.books(this.query, this.category).subscribe({
      next: b => {
        this.books.set(b || []);
        this.categories.set([...new Set((b || []).map(x => x.categories || '').filter(Boolean))]);
        this.loading.set(false);
        this.loadFavorites();
      },
      error: e => {
        this.loading.set(false);
        this.error.set(e.status === 401 ? 'Votre session a expiré. Reconnectez-vous.' : 'Le catalogue est indisponible. Vérifiez que le backend est démarré.');
      }
    });
  }

  private loadFavorites() {
    const id = this.userId();
    if (!id) { this.favoriteIds.set(new Set()); return; }
    this.api.favorites(id).subscribe({
      next: rows => this.favoriteIds.set(new Set((rows || []).map(x => Number(x.bookId)))),
      error: () => this.error.set('Impossible de charger vos favoris. Vérifiez le service des interactions.')
    });
  }

  isFavorite(bookId: number) { return this.favoriteIds().has(bookId); }

  toggleFavorite(book: Book) {
    const studentId = this.userId();
    if (!studentId) { this.error.set('Votre session utilisateur est introuvable. Déconnectez-vous puis reconnectez-vous.'); return; }
    const wasFavorite = this.isFavorite(book.id);
    this.busy.update(current => new Set(current).add(book.id));
    const request: Observable<unknown> = wasFavorite
      ? this.api.removeFavorite(studentId, book.id)
      : this.api.addFavorite(studentId, book.id);
    request.subscribe({
      next: () => {
        this.favoriteIds.update(current => {
          const next = new Set(current);
          if (wasFavorite) next.delete(book.id); else next.add(book.id);
          return next;
        });
        this.busy.update(current => { const next = new Set(current); next.delete(book.id); return next; });
        this.error.set(wasFavorite ? 'Livre retiré des favoris.' : 'Livre ajouté aux favoris.');
      },
      error: (err: HttpErrorResponse) => {
        this.busy.update(current => { const next = new Set(current); next.delete(book.id); return next; });
        this.error.set(err.status === 404 && wasFavorite ? 'Ce livre n’était déjà plus dans vos favoris.' : 'Échec de la mise à jour des favoris. Vérifiez que vous êtes connecté.');
        this.loadFavorites();
      }
    });
  }
}