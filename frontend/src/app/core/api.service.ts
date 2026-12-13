import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Book, Interaction, User } from '../models';

const API = '/api';

@Injectable({ providedIn: 'root' })
export class ApiService {
  constructor(private http: HttpClient) {}

  books(q = '', category = ''): Observable<Book[]> {
    let p = new HttpParams();
    if (q) p = p.set('q', q);
    if (category) p = p.set('category', category);
    return this.http.get<Book[]>(API + '/books', { params: p });
  }
  book(id: number) { return this.http.get<Book>(API + '/books/' + id); }
  profile(id: number) { return this.http.get<User>(API + '/users/' + id); }
  updateProfile(id: number, data: { interests: string; studyProgram: string; preferredLanguage: string }) {
    return this.http.put<User>(API + '/users/' + id + '/interests', data);
  }
  interactions(id: number) { return this.http.get<Interaction[]>(API + '/interactions/students/' + id); }
  bookReviews(id: number) { return this.http.get<Interaction[]>(API + '/interactions/books/' + id); }
  favorites(id: number) { return this.http.get<Interaction[]>(API + '/interactions/favorites/' + id); }
  addFavorite(studentId: number, bookId: number) {
    return this.http.post<Interaction>(API + '/interactions/favorites/' + studentId + '/' + bookId, {});
  }
  removeFavorite(studentId: number, bookId: number) {
    return this.http.delete<void>(API + '/interactions/favorites/' + studentId + '/' + bookId);
  }
  addInteraction(data: Interaction) { return this.http.post<Interaction>(API + '/interactions', data); }
  feedback(studentId: number, bookId: number, accepted: boolean) {
    return this.http.post(API + '/interactions/feedback', { studentId, bookId, accepted });
  }
  recommendations(id: number, limit = 12) {
    return this.http.get<{ recommendations: Array<{ book: Book; score: number; reason: string }> }>(
      API + '/recommendations/' + id, { params: { limit } }
    );
  }
  overview() { return this.http.get<Record<string, number>>('/api/analytics/overview'); }
  topBooks() { return this.http.get<Array<{ bookId: number; views: number }>>('/api/analytics/top-books'); }
  createBook(book: Partial<Book>) { return this.http.post<Book>(API + '/books', book); }
  updateBook(id: number, book: Partial<Book>) { return this.http.put<Book>(API + '/books/' + id, book); }
  deleteBook(id: number) { return this.http.delete(API + '/books/' + id); }
  importCsv(file: File) {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<{ imported: number; rejected: number }>('/api/books/import/csv', form);
  }
  importExternal(q: string) {
    return this.http.post<{ imported: number; updated: number }>('/api/books/import/google-books', null, { params: { q } });
  }
  importOpenLibrary(q: string) {
    return this.http.post<{ imported: number; updated: number }>('/api/books/import/open-library', null, { params: { q } });
  }
  reindex() { return this.http.post('/api/recommendations/reindex', {}); }
}