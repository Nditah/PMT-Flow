#!/bin/sh
set -eu
umask 077
cat > /var/lib/pgadmin/pgpass <<EOF
postgres:5432:${POSTGRES_DB}:${POSTGRES_USER}:${POSTGRES_PASSWORD}
EOF
chmod 600 /var/lib/pgadmin/pgpass
exec /entrypoint.sh
