import os, time, random, bcrypt, mysql.connector
random.seed(42)
host=os.getenv("DB_HOST","localhost"); user=os.getenv("DB_USER","recoia"); password=os.getenv("DB_PASSWORD","recoia")
conn=None
for _ in range(40):
    try:
        conn=mysql.connector.connect(host=host,user=user,password=password)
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
books=[("9780132350884","Clean Code","Robert C. Martin","Informatique","Pratiques de programmation et conception logicielle"),
("9780262033848","Introduction to Algorithms","Thomas H. Cormen","Informatique","Algorithmes et structures de données"),
("978013 kann","Design Patterns","Erich Gamma","Informatique","Patrons de conception orientée objet"),
("9782070360024","L'Étranger","Albert Camus","Littérature","Roman sur l'absurde et la condition humaine"),
("9780156012195","Le Petit Prince","Antoine de Saint-Exupéry","Littérature","Conte philosophique sur l'amitié et le voyage"),
("9780321751041","The Art of Computer Programming","Donald Knuth","Informatique","Analyse des algorithmes"),
("9781491950296","Learning Python","Mark Lutz","Programmation","Apprentissage du langage Python"),
("9781449355739","Designing Data-Intensive Applications","Martin Kleppmann","Bases de données","Architecture et systèmes distribués"),
("9780134685991","Effective Java","Joshua Bloch","Programmation","Bonnes pratiques Java"),
("9781101985669","Sapiens","Yuval Noah Harari","Histoire","Histoire de l'humanité")]
for isbn,title,author,cat,desc in books:
    if isbn=="978013 kann": continue
    cur.execute("INSERT IGNORE INTO books(isbn,title,authors,categories,description,language) VALUES(%s,%s,%s,%s,%s,'en')",(isbn,title,author,cat,desc))
conn.commit()
cur.close(); conn.close()
print("Seed terminé: 30 étudiants + 1 administrateur + catalogue de démonstration.")
print("Etudiants: student01@recoia.test ... student30@recoia.test / Student123!")
print("Admin: admin@recoia.test / Admin123!")
