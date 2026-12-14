import { Component, OnInit, signal } from '@angular/core';
import { NgFor, NgIf } from '@angular/common';
import { RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { switchMap, catchError } from 'rxjs/operators';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Book } from '../models';

@Component({
  standalone: true,
  imports: [NgFor, NgIf, RouterLink],
  template: `
<section class="mx-auto max-w-[1440px] px-5 py-12 lg:px-10">
  <span class="text-xs font-bold uppercase tracking-[.2em] text-clay">Votre collection</span>
  <h1 class="serif mt-2 text-4xl font-bold text-cocoa">Mes favoris</h1>
  <p class="mt-2 muted">Les livres que vous souhaitez garder près de vous.</p>
  <p *ngIf="loading()" class="py-12 text-center muted">Chargement de vos favoris…</p>
  <p *ngIf="error()" class="mt-5 rounded-xl bg-red-50 p-3 text-sm text-red-700">{{error()}}</p>
  <div class="mt-8 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
    <article *ngFor="let b of books()" class="card p-4">
      <a [routerLink]="['/livre',b.id]"><img class="cover h-56 w-full rounded-2xl" [src]="b.thumbnailUrl||fallback" [alt]="b.title"><h3 class="serif mt-4 text-xl font-bold text-cocoa">{{b.title}}</h3><p class="mt-1 text-sm muted">{{b.authors}}</p></a>
      <button class="btn-soft mt-4 w-full" [disabled]="busy().has(b.id)" (click)="remove(b)">Retirer des favoris</button>
    </article>
  </div>
  <div *ngIf="!loading()&&!books().length&&!error()" class="card mt-8 p-12 text-center"><p class="serif text-2xl font-bold text-cocoa">Votre liste est encore vide</p><p class="mt-2 muted">Explorez le catalogue et ajoutez les livres que vous aimez.</p><a routerLink="/catalogue" class="btn-primary mt-5 inline-block">Explorer le catalogue</a></div>
</section>`
})
export class FavoritesPage implements OnInit {
  books = signal<Book[]>([]);
  loading = signal(false);
  error = signal('');
  busy = signal<Set<number>>(new Set());
  fallback = 'https://placehold.co/420x600/e9d9cd/592222?text=RecoIA';
  constructor(private api: ApiService, private auth: AuthService) {}

  ngOnInit() { this.load(); }

  private userId(): number | null {
    const id = this.auth.user()?.id ?? this.auth.user()?.userId;
    return typeof id === 'number' && id > 0 ? id : null;
  }

  load() {
    const id = this.userId();
    if (!id) { this.error.set('Session utilisateur introuvable. Reconnectez-vous.'); return; }
    this.loading.set(true);
    this.error.set('');
    this.api.favorites(id).pipe(
      switchMap(rows => {
        const ids = [...new Set((rows || []).map(x => Number(x.bookId)).filter(x => Number.isFinite(x) && x > 0))];
        return ids.length ? forkJoin(ids.map(bookId => this.api.book(bookId).pipe(catchError(() => of(null))))) : of([]);
      })
    ).subscribe({
      next: rows => { this.books.set(rows.filter((b): b is Book => !!b)); this.loading.set(false); },
      error: () => { this.loading.set(false); this.error.set('Impossible de récupérer vos favoris depuis le serveur.'); }
    });
  }

  remove(book: Book) {
    const id = this.userId();
    if (!id) { this.error.set('Session utilisateur introuvable. Reconnectez-vous.'); return; }
    this.busy.update(current => new Set(current).add(book.id));
    this.api.removeFavorite(id, book.id).subscribe({
      next: () => {
        this.books.update(current => current.filter(x => x.id !== book.id));
        this.busy.update(current => { const next = new Set(current); next.delete(book.id); return next; });
      },
      error: () => {
        this.busy.update(current => { const next = new Set(current); next.delete(book.id); return next; });
        this.error.set('Impossible de retirer ce livre des favoris.');
      }
    });
  }
}