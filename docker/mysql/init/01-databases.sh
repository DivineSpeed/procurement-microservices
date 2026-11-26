#!/bin/bash
# Runs ONCE, when the MySQL container starts on an EMPTY data volume (MySQL image: /docker-entrypoint-initdb.d).
# Creates one database and one user per microservice; each user only has rights on its own database
# ("one independent database per microservice"). Passwords come from environment variables (.env), never from this file.
set -euo pipefail

create_service_db() {
  local db="$1" user="$2" password="$3"
  if [ -z "$password" ]; then
    echo "[init] missing password for user '$user' (check .env)" >&2
    exit 1
  fi
  echo "[init] database $db, user $user"
  mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" <<SQL
CREATE DATABASE IF NOT EXISTS \`${db}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS '${user}'@'%' IDENTIFIED BY '${password}';
GRANT ALL PRIVILEGES ON \`${db}\`.* TO '${user}'@'%';
SQL
}

create_service_db produit_db     produit     "${PRODUIT_DB_PASSWORD:-}"
create_service_db fournisseur_db fournisseur "${FOURNISSEUR_DB_PASSWORD:-}"
create_service_db operateur_db   operateur   "${OPERATEUR_DB_PASSWORD:-}"
create_service_db facture_db     facture     "${FACTURE_DB_PASSWORD:-}"

# Temporary: the monolith's database, until achat-service is removed (last issue of Phase 3)
create_service_db achatdb        achat       "${ACHAT_DB_PASSWORD:-}"

mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" -e "FLUSH PRIVILEGES;"
echo "[init] done"
