#!/usr/bin/env bash
# Print a signed Gmail connect link for a Pickle username.
# Usage: ./scripts/gmail-connect-link.sh [username] [days]
set -euo pipefail
cd "$(dirname "$0")/.."

USERNAME="${1:-rakesh}"
DAYS="${2:-30}"
[[ "$USERNAME" =~ ^[a-z0-9_]{3,20}$ ]] || { echo "Invalid username" >&2; exit 1; }

export PGPASSWORD=$(grep '^DB_PASSWORD=' local.properties | cut -d= -f2-)
PSQL=(psql -At "host=aws-1-ap-south-1.pooler.supabase.com port=5432 dbname=postgres user=postgres.bvurjoitvqnakixktkhv sslmode=require")

USER_ID=$("${PSQL[@]}" -c "select id from public.profiles where username='$USERNAME';")
[ -n "$USER_ID" ] || { echo "No Pickle user @$USERNAME" >&2; exit 1; }
SECRET=$("${PSQL[@]}" -c "select value from private.app_config where key='push_function_secret';")
EXP=$(($(date +%s) + DAYS * 86400))
SIG=$(printf '%s' "$USER_ID.$EXP" | openssl dgst -sha256 -hmac "$SECRET" -binary | base64 | tr '+/' '-_' | tr -d '=\n')

echo "https://bvurjoitvqnakixktkhv.supabase.co/functions/v1/gmail-bot/connect?user=$USER_ID&exp=$EXP&sig=$SIG"
