-- In-app Gmail bot management: service-role RPCs for the authenticated
-- Edge Function routes (list accounts, read token only for revoke, delete).

create or replace function public.gmail_bot_user_accounts(p_user uuid)
returns table (
    id uuid,
    gmail_email text,
    connected_at timestamptz,
    last_checked_at timestamptz,
    last_error text
)
language sql
stable
security definer
set search_path = private, public, pg_temp
as $$
    select id, gmail_email, created_at, last_checked_at, last_error
    from private.gmail_accounts
    where user_id = p_user
    order by created_at;
$$;

create or replace function public.gmail_bot_account_token(p_user uuid, p_account uuid)
returns text
language sql
stable
security definer
set search_path = private, public, pg_temp
as $$
    select refresh_token
    from private.gmail_accounts
    where id = p_account and user_id = p_user;
$$;

create or replace function public.gmail_bot_delete_account(p_user uuid, p_account uuid)
returns boolean
language plpgsql
security definer
set search_path = private, public, pg_temp
as $$
declare
    v_count int;
begin
    delete from private.gmail_accounts
    where id = p_account and user_id = p_user;
    get diagnostics v_count = row_count;
    return v_count > 0;
end;
$$;

revoke all on function public.gmail_bot_user_accounts(uuid) from public, anon, authenticated;
revoke all on function public.gmail_bot_account_token(uuid, uuid) from public, anon, authenticated;
revoke all on function public.gmail_bot_delete_account(uuid, uuid) from public, anon, authenticated;

grant execute on function public.gmail_bot_user_accounts(uuid) to service_role;
grant execute on function public.gmail_bot_account_token(uuid, uuid) to service_role;
grant execute on function public.gmail_bot_delete_account(uuid, uuid) to service_role;
