import { Injectable,signal } from '@angular/core'; import { HttpClient } from '@angular/common/http'; import { Observable,tap } from 'rxjs'; import { User } from '../models';
const API='/api';
@Injectable({providedIn:'root'}) export class AuthService{
 private readonly storageKey='recoia.session'; readonly user=signal<User|null>(this.read());
 constructor(private http:HttpClient){}
 private read():User|null{try{return JSON.parse(sessionStorage.getItem(this.storageKey)||'null')}catch{return null}}
 login(email:string,password:string):Observable<User>{return this.http.post<User>(API+'/auth/login',{email,password}).pipe(tap(u=>this.save(u)))}
 register(data:{fullName:string;email:string;password:string;interests:string;studyProgram:string;preferredLanguage:string}):Observable<unknown>{return this.http.post(API+'/auth/register',data)}
 save(user:User){sessionStorage.setItem(this.storageKey,JSON.stringify(user));this.user.set(user)}
 logout(){sessionStorage.removeItem(this.storageKey);this.user.set(null)}
 token(){return this.user()?.token||null}
 isAdmin(){return this.user()?.role?.toUpperCase()==='ADMIN'}
 isLoggedIn(){return !!this.token()}
}