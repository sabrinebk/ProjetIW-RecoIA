-- À exécuter avec un compte administrateur MySQL.
CREATE DATABASE IF NOT EXISTS recoia_users CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS recoia_catalog CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS recoia_interactions CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS recoia_recommendations CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS recoia_analytics CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'recoia'@'localhost' IDENTIFIED BY 'recoia';
CREATE USER IF NOT EXISTS 'recoia'@'127.0.0.1' IDENTIFIED BY 'recoia';
GRANT ALL PRIVILEGES ON recoia_users.* TO 'recoia'@'localhost';
GRANT ALL PRIVILEGES ON recoia_catalog.* TO 'recoia'@'localhost';
GRANT ALL PRIVILEGES ON recoia_interactions.* TO 'recoia'@'localhost';
GRANT ALL PRIVILEGES ON recoia_recommendations.* TO 'recoia'@'localhost';
GRANT ALL PRIVILEGES ON recoia_analytics.* TO 'recoia'@'localhost';
GRANT ALL PRIVILEGES ON recoia_users.* TO 'recoia'@'127.0.0.1';
GRANT ALL PRIVILEGES ON recoia_catalog.* TO 'recoia'@'127.0.0.1';
GRANT ALL PRIVILEGES ON recoia_interactions.* TO 'recoia'@'127.0.0.1';
GRANT ALL PRIVILEGES ON recoia_recommendations.* TO 'recoia'@'127.0.0.1';
GRANT ALL PRIVILEGES ON recoia_analytics.* TO 'recoia'@'127.0.0.1';
FLUSH PRIVILEGES;
