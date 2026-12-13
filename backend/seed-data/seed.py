import os, time, random, bcrypt, mysql.connector
random.seed(42)
host=os.getenv("DB_HOST","localhost"); port=int(os.getenv("DB_PORT","3308")); user=os.getenv("DB_USER","recoia"); password=os.getenv("DB_PASSWORD","recoia")
conn=None
for _ in range(40):
    try:
        conn=mysql.connector.connect(host=host,port=port,user=user,password=password)
        break
    except Exception:
        time.sleep(3)
if conn is None: raise RuntimeError("MySQL indisponible")
cur=conn.cursor()
cur.execute("CREATE DATABASE IF NOT EXISTS recoia_users")
cur.execute("USE recoia_users")
cur.execute("""CREATE TABLE IF NOT EXISTS users (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, full_name VARCHAR(120) NOT NULL, email VARCHAR(180) NOT NULL UNIQUE,
 password_hash VARCHAR(255) NOT NULL, role VARCHAR(20) NOT NULL DEFAULT 'STUDENT', interests VARCHAR(1000),
 study_program VARCHAR(120), preferred_language VARCHAR(10), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)""")
hashed=bcrypt.hashpw(b"Student123!",bcrypt.gensalt()).decode()
for i in range(1,31):
    interests=random.choice(["informatique intelligence artificielle","littérature histoire","science mathématiques","développement web bases de données","psychologie philosophie"])
    cur.execute("INSERT IGNORE INTO users(full_name,email,password_hash,role,interests,study_program,preferred_language) VALUES(%s,%s,%s,'STUDENT',%s,%s,'fr')",
      (f"Etudiant Demo {i:02d}",f"student{i:02d}@recoia.test",hashed,interests,random.choice(["Informatique","Sciences","Lettres","Médecine"])))
cur.execute("INSERT IGNORE INTO users(full_name,email,password_hash,role,interests,study_program,preferred_language) VALUES('Administrateur RecoIA','admin@recoia.test',%s,'ADMIN','','Administration','fr')",(bcrypt.hashpw(b"Admin123!",bcrypt.gensalt()).decode(),))
conn.commit()
cur.execute("CREATE DATABASE IF NOT EXISTS recoia_catalog")
cur.execute("USE recoia_catalog")
cur.execute("""CREATE TABLE IF NOT EXISTS books (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, isbn VARCHAR(30) UNIQUE, title VARCHAR(500) NOT NULL, authors VARCHAR(1000),
 categories VARCHAR(200), description TEXT, published_year INT, thumbnail_url VARCHAR(1000), language VARCHAR(40),
 average_rating DOUBLE DEFAULT 0, ratings_count INT DEFAULT 0, active BOOLEAN DEFAULT TRUE, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)""")
conn.commit()

cur.execute("CREATE DATABASE IF NOT EXISTS recoia_interactions")
cur.execute("USE recoia_interactions")
cur.execute("""CREATE TABLE IF NOT EXISTS interactions (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, student_id BIGINT NOT NULL, book_id BIGINT NOT NULL,
 type VARCHAR(30) NOT NULL, rating INT, comment VARCHAR(3000), accepted BOOLEAN,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, INDEX(student_id), INDEX(book_id))""")

cur.close(); conn.close()
print("Seed terminé : comptes de démonstration et schémas MySQL prêts. Le catalogue sera alimenté par Goodbooks-10k et les API.")
print("Etudiants: student01@recoia.test ... student30@recoia.test / Student123!")
print("Admin: admin@recoia.test / Admin123!")
