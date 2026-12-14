export interface User { id:number; userId?:number; fullName:string; email:string; role:'STUDENT'|'ADMIN'|string; interests?:string; studyProgram?:string; preferredLanguage?:string; token?:string }
export interface Book { id:number; title:string; isbn?:string; authors?:string; categories?:string; description?:string; publishedYear?:number; thumbnailUrl?:string; language?:string; averageRating?:number; ratingsCount?:number }
export interface Interaction { id?:number; studentId:number; userName?:string; bookId:number; type:string; rating?:number; comment?:string; accepted?:boolean; createdAt?:string }
export interface Recommendation { book:Book; score:number; reason:string }
export interface ApiError { error?:string; message?:string }