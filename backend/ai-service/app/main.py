from fastapi import FastAPI
from pydantic import BaseModel, Field
from typing import Optional
from collections import defaultdict
import re, math

app = FastAPI(title="RecoIA AI Service", version="1.0.0")
DEMO_BOOKS = [
 {"id":1,"title":"Introduction à l'intelligence artificielle","description":"Apprentissage automatique, algorithmes et intelligence artificielle","categories":"Informatique IA","authors":"Collectif"},
 {"id":2,"title":"Bases de données relationnelles","description":"SQL, conception et systèmes de gestion de bases de données","categories":"Informatique","authors":"A. Martin"},
 {"id":3,"title":"Le petit prince","description":"Conte poétique sur l'amitié, le voyage et la découverte","categories":"Littérature Jeunesse","authors":"Antoine de Saint-Exupéry"}]
class RecommendationRequest(BaseModel):
 student_id:int
 interests:str=""
 limit:int=Field(default=10,ge=1,le=50)
 books:Optional[list[dict]]=None
 interactions:Optional[list[dict]]=None
def value(x, snake, camel, default=None): return x.get(snake, x.get(camel, default))
def tokens(s): return set(re.findall(r"[a-zà-ÿ0-9]{2,}",(s or "").lower()))
def cosine(a,b): return len(a&b)/math.sqrt(len(a)*len(b)) if a and b else 0.0
@app.get("/health")
def health(): return {"status":"UP","engine":"hybrid-content-collaborative"}
@app.post("/reindex")
def reindex(): return {"status":"accepted","message":"Le moteur est prêt à recevoir le snapshot du catalogue"}
@app.post("/recommend")
def recommend(req:RecommendationRequest):
 books=req.books or DEMO_BOOKS
 interactions=req.interactions or []
 history=[x for x in interactions if int(value(x,"student_id","studentId",-1))==req.student_id]
 seen={int(value(x,"book_id","bookId")) for x in history if x.get("type") in ("VIEW","RATING","REJECT","FAVORITE")}
 rejected={int(value(x,"book_id","bookId")) for x in history if x.get("type")=="REJECT" or (x.get("type")=="RECOMMENDATION_FEEDBACK" and x.get("accepted") is False)}
 liked={int(value(x,"book_id","bookId")) for x in history if int(x.get("rating") or 0)>=4}
 profile=tokens(req.interests+" "+" ".join(str(b.get("title",""))+" "+str(b.get("description","")) for b in books if int(b.get("id",-1)) in liked))
 by_student=defaultdict(set)
 for x in interactions:
  if int(x.get("rating") or 0)>=4: by_student[int(value(x,"student_id","studentId"))].add(int(value(x,"book_id","bookId")) )
 collaborative=defaultdict(float)
 for sid,items in by_student.items():
  if sid==req.student_id: continue
  overlap=len(liked&items)
  if overlap:
   for bid in items-liked: collaborative[bid]+=overlap/max(1,len(liked|items))
 weight=min(.65,len(history)/12*.65)
 ranked=[]
 for b in books:
  bid=int(b.get("id",0))
  if bid in seen or bid in rejected: continue
  content=cosine(profile,tokens(" ".join(str(b.get(k,"")) for k in ("title","description","categories","authors"))))
  collab=collaborative[bid]
  score=(1-weight)*content+weight*collab
  if score>0: ranked.append({"book":b,"score":round(score,4),"reason":"Proche de vos centres d'intérêt" if content>=collab else "Apprécié par des étudiants aux goûts proches"})
 # Cold-start fallback: when profile/history has no overlap with metadata,
 # recommend unseen books using their available catalogue/Goodreads popularity.
 if not ranked:
  for b in books:
   bid=int(b.get("id",0))
   if bid in seen or bid in rejected: continue
   rating=float(value(b,"average_rating","averageRating",0) or 0)
   count=int(value(b,"ratings_count","ratingsCount",0) or 0)
   popularity=(max(0.0,min(5.0,rating))/5.0)+(min(max(count,0),10000)/100000.0)
   ranked.append({"book":b,"score":round(max(popularity,0.01),4),"reason":"Suggestion de découverte basée sur la popularité du catalogue"})
 ranked.sort(key=lambda x:x["score"],reverse=True)
 return {"studentId":req.student_id,"strategy":"hybrid-content-collaborative","recommendations":ranked[:req.limit]}
