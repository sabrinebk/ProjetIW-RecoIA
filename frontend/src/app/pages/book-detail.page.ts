import { Component, OnInit, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { NgIf, NgFor, DatePipe } from '@angular/common';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Book, Interaction } from '../models';

@Component({
  standalone: true,
  imports: [FormsModule, NgIf, NgFor, DatePipe, RouterLink],
  template: `
<section class="mx-auto max-w-[1440px] px-5 py-12 lg:px-10">
  <a routerLink="/catalogue" class="text-sm font-bold text-clay">← Retour au catalogue</a>
  <div *ngIf="book() as b" class="mt-7 grid items-start gap-8 xl:grid-cols-[minmax(0,1.5fr)_minmax(320px,.9fr)]">
    <div class="grid gap-8 md:grid-cols-[260px_1fr]">
      <img class="cover h-[390px] w-full rounded-[28px] shadow-soft" [src]="b.thumbnailUrl||fallback" [alt]="b.title">
      <div>
        <span class="text-xs font-bold uppercase tracking-[.2em] text-clay">{{b.categories||'Livre'}}</span>
        <h1 class="serif mt-3 text-4xl font-bold text-cocoa">{{b.title}}</h1><p class="mt-3 text-lg muted">{{b.authors}}</p>
        <div class="mt-5 flex flex-wrap gap-3 text-sm"><span class="rounded-full bg-[#f5e9e1] px-4 py-2 text-wine">★ {{b.averageRating||'Pas encore noté'}}</span><span class="rounded-full bg-[#f5e9e1] px-4 py-2 text-wine">{{b.publishedYear||'Année inconnue'}}</span><span class="rounded-full bg-[#f5e9e1] px-4 py-2 text-wine">{{b.language||'Langue non précisée'}}</span></div>
        <h2 class="serif mt-8 text-2xl font-bold text-cocoa">À propos de ce livre</h2><p class="mt-3 whitespace-pre-line leading-8 text-[#806d64]">{{b.description||'Aucune description disponible pour le moment.'}}</p>
        <div class="mt-7 grid max-w-xl gap-4 rounded-2xl border border-[#eee3dc] bg-white p-5 sm:grid-cols-2">
          <label class="text-sm font-semibold text-cocoa">Votre note<select class="field mt-2" [(ngModel)]="rating"><option [ngValue]="5">★★★★★ — Excellent</option><option [ngValue]="4">★★★★ — Très bien</option><option [ngValue]="3">★★★ — Bien</option><option [ngValue]="2">★★ — Moyen</option><option [ngValue]="1">★ — À améliorer</option></select></label>
          <button class="btn-primary self-end" (click)="rate(b)">Envoyer ma note</button>
          <button class="btn-soft sm:col-span-2" [disabled]="favoriteBusy()" (click)="toggleFavorite(b)">{{isFavorite()?'♥ Retirer des favoris':'♡ Ajouter aux favoris'}}</button>
        </div>
        <div class="mt-6 max-w-xl rounded-2xl border border-[#eee3dc] bg-white p-5"><h3 class="serif text-xl font-bold text-cocoa">Laisser un commentaire</h3><textarea class="field mt-3" rows="3" [(ngModel)]="comment" placeholder="Qu'avez-vous pensé de ce livre ?"></textarea><button class="btn-primary mt-3" (click)="sendComment(b)" [disabled]="!comment.trim()">Publier mon commentaire</button></div>
        <p *ngIf="message()" class="mt-4 text-sm font-semibold text-clay">{{message()}}</p>
      </div>
    </div>
    <aside class="rounded-2xl border border-[#eee3dc] bg-white p-6">
      <div class="flex items-center justify-between gap-3"><h2 class="serif text-2xl font-bold text-cocoa">Avis des lecteurs</h2><span class="rounded-full bg-[#f5e9e1] px-3 py-1 text-xs font-bold text-clay">{{reviews().length}}</span></div>
      <p class="mt-2 text-sm muted">Les notes et commentaires publiés par tous les lecteurs.</p>
      <div *ngIf="!reviews().length" class="py-10 text-center text-sm muted">Aucun avis pour ce livre pour le moment.</div>
      <article *ngFor="let r of reviews()" class="mt-5 border-t border-[#f0e7e1] pt-5"><div class="flex items-start justify-between gap-3"><div><p class="font-semibold text-cocoa">{{r.userName||'Lecteur'}}</p><p class="mt-1 text-xs muted">{{r.createdAt?(r.createdAt|date:'dd/MM/yyyy'):'Date inconnue'}}</p></div><span *ngIf="r.type==='RATING'" class="text-sm font-bold text-amber-600">{{'★'.repeat(r.rating||0)}} <span class="text-cocoa">{{r.rating}}/5</span></span></div><p *ngIf="r.comment" class="mt-3 whitespace-pre-line text-sm leading-6 text-[#806d64]">{{r.comment}}</p></article>
    </aside>
  </div>
  <div *ngIf="!book()" class="py-24 text-center muted">Chargement du livre…</div>
</section>`
})
export class BookDetailPage implements OnInit {
  book = signal<Book | null>(null);
  reviews = signal<Interaction[]>([]);
  isFavorite = signal(false);
  favoriteBusy = signal(false);
  rating = 5;
  comment = '';
  message = signal('');
  fallback = 'https://placehold.co/420x600/e9d9cd/592222?text=RecoIA';
  constructor(private route: ActivatedRoute, private api: ApiService, private auth: AuthService) {}

  ngOnInit() {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.api.book(id).subscribe({
      next: b => {
        this.book.set(b);
        this.loadReviews(id);
        const uid = this.uid();
        if (uid) {
          this.api.addInteraction({ studentId: uid, bookId: id, type: 'VIEW' }).subscribe();
          this.api.favorites(uid).subscribe({ next: rows => this.isFavorite.set((rows || []).some(x => Number(x.bookId) === id)) });
        }
      },
      error: () => this.message.set('Impossible de charger ce livre.')
    });
  }

  loadReviews(id: number) {
    this.api.bookReviews(id).subscribe({ next: r => this.reviews.set(r || []), error: () => this.reviews.set([]) });
  }
  uid(): number {
    const rawId = this.auth.user()?.id ?? this.auth.user()?.userId;
    const id = Number(rawId);
    return Number.isSafeInteger(id) && id > 0 ? id : 0;
  }
  rate(b: Book) {
    if (!this.uid()) { this.message.set('Reconnectez-vous pour noter ce livre.'); return; }
    this.api.addInteraction({ studentId: this.uid(), bookId: b.id, type: 'RATING', rating: this.rating }).subscribe({
      next: () => { this.message.set('Merci ! Votre note a été enregistrée.'); this.loadReviews(b.id); },
      error: () => this.message.set('Votre note n’a pas pu être enregistrée.')
    });
  }
  toggleFavorite(b: Book) {
    const id = this.uid();
    if (!id) { this.message.set('Reconnectez-vous pour gérer vos favoris.'); return; }
    const wasFavorite = this.isFavorite();
    this.favoriteBusy.set(true);
    const request: Observable<unknown> = wasFavorite
      ? this.api.removeFavorite(id, b.id)
      : this.api.addFavorite(id, b.id);
    request.subscribe({
      next: () => { this.isFavorite.set(!wasFavorite); this.favoriteBusy.set(false); this.message.set(wasFavorite ? 'Livre retiré de vos favoris.' : 'Livre ajouté à vos favoris.'); },
      error: () => { this.favoriteBusy.set(false); this.message.set('Impossible de modifier vos favoris. Réessayez.'); }
    });
  }
  sendComment(b: Book) {
    if (!this.uid()) { this.message.set('Reconnectez-vous pour commenter ce livre.'); return; }
    if (!this.comment.trim()) return;
    this.api.addInteraction({ studentId: this.uid(), bookId: b.id, type: 'COMMENT', comment: this.comment.trim() }).subscribe({
      next: () => { this.comment = ''; this.message.set('Votre commentaire a été publié.'); this.loadReviews(b.id); },
      error: () => this.message.set('Impossible de publier le commentaire.')
    });
  }
}