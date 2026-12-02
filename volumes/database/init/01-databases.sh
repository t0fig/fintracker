# Runs once, on an empty volume. Each login owns one database and cannot connect to the other.
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
  -v api_user="$API_DATABASE_USER" -v api_password="$API_DATABASE_PASSWORD" \
  -v iam_user="$IAM_DATABASE_USER" -v iam_password="$IAM_DATABASE_PASSWORD" <<'SQL'
create role :"api_user" login password :'api_password';
create role :"iam_user" login password :'iam_password';
create database fintracker_db owner :"api_user";
create database keycloak_db owner :"iam_user";
revoke all on database fintracker_db from public;
revoke all on database keycloak_db from public;
revoke connect on database postgres from public;
SQL
