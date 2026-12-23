-- Gmail digest bot: OAuth tokens live in the private schema, reachable only
-- through service-role RPCs used by the gmail-bot Edge Function.

create extension if not exists pg_cron;

create table if not exists private.gmail_accounts (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    gmail_email text not null,
    refresh_token text not null,
    last_checked_at timestamptz not null default now(),
    last_error text,
    created_at timestamptz not null default now(),
    unique (user_id, gmail_email)
);

create table if not exists private.gmail_seen_messages (
    gmail_account_id uuid not null references private.gmail_accounts(id) on delete cascade,
    message_id text not null,
    seen_at timestamptz not null default now(),
    primary key (gmail_account_id, message_id)
);

grant usage on schema private to service_role;
grant select, insert, update, delete on private.gmail_accounts, private.gmail_seen_messages to service_role;

-- ---------------------------------------------------------------------------
-- Service-role RPCs (never exposed to anon/authenticated)
-- ---------------------------------------------------------------------------

create or replace function public.gmail_bot_upsert_account(
    p_user uuid,
    p_email text,
    p_refresh_token text
)
returns void
language sql
security definer
set search_path = private, public, pg_temp
as $$
    insert into private.gmail_accounts (user_id, gmail_email, refresh_token, last_checked_at, last_error)
    values (p_user, lower(trim(p_email)), p_refresh_token, now(), null)
    on conflict (user_id, gmail_email) do update
        set refresh_token = excluded.refresh_token,
            last_checked_at = now(),
            last_error = null;
$$;

create or replace function public.gmail_bot_account_list()
returns table (
    id uuid,
    user_id uuid,
    gmail_email text,
    refresh_token text,
    last_checked_at timestamptz
)
language sql
security definer
set search_path = private, public, pg_temp
as $$
    select id, user_id, gmail_email, refresh_token, last_checked_at
    from private.gmail_accounts
    order by created_at;
$$;

create or replace function public.gmail_bot_claim_message(p_account uuid, p_message_id text)
returns boolean
language plpgsql
security definer
set search_path = private, public, pg_temp
as $$
declare
    v_inserted int;
begin
    insert into private.gmail_seen_messages (gmail_account_id, message_id)
    values (p_account, p_message_id)
    on conflict do nothing;
    get diagnostics v_inserted = row_count;
    return v_inserted > 0;
end;
$$;

create or replace function public.gmail_bot_release_message(p_account uuid, p_message_id text)
returns void
language sql
security definer
set search_path = private, public, pg_temp
as $$
    delete from private.gmail_seen_messages
    where gmail_account_id = p_account and message_id = p_message_id;
$$;

create or replace function public.gmail_bot_account_result(
    p_account uuid,
    p_checked_at timestamptz,
    p_error text
)
returns void
language sql
security definer
set search_path = private, public, pg_temp
as $$
    update private.gmail_accounts
    set last_checked_at = coalesce(p_checked_at, last_checked_at),
        last_error = p_error
    where id = p_account;
$$;

revoke all on function public.gmail_bot_upsert_account(uuid, text, text) from public, anon, authenticated;
revoke all on function public.gmail_bot_account_list() from public, anon, authenticated;
revoke all on function public.gmail_bot_claim_message(uuid, text) from public, anon, authenticated;
revoke all on function public.gmail_bot_release_message(uuid, text) from public, anon, authenticated;
revoke all on function public.gmail_bot_account_result(uuid, timestamptz, text) from public, anon, authenticated;

grant execute on function public.gmail_bot_upsert_account(uuid, text, text) to service_role;
grant execute on function public.gmail_bot_account_list() to service_role;
grant execute on function public.gmail_bot_claim_message(uuid, text) to service_role;
grant execute on function public.gmail_bot_release_message(uuid, text) to service_role;
grant execute on function public.gmail_bot_account_result(uuid, timestamptz, text) to service_role;

-- ---------------------------------------------------------------------------
-- Poll every 5 minutes through pg_net (same pattern as send-push)
-- ---------------------------------------------------------------------------

insert into private.app_config (key, value)
values ('gmail_bot_url', 'https://bvurjoitvqnakixktkhv.supabase.co/functions/v1/gmail-bot/check')
on conflict (key) do update set value = excluded.value;

do $$
begin
    if exists (select 1 from cron.job where jobname = 'pickle-gmail-bot-check') then
        perform cron.unschedule('pickle-gmail-bot-check');
    end if;
end;
$$;

select cron.schedule(
    'pickle-gmail-bot-check',
    '*/5 * * * *',
    $job$
    select net.http_post(
        url := (select value from private.app_config where key = 'gmail_bot_url'),
        body := '{}'::jsonb,
        headers := jsonb_build_object(
            'Content-Type', 'application/json',
            'x-pickle-secret', (select value from private.app_config where key = 'push_function_secret')
        ),
        timeout_milliseconds := 100000
    );
    $job$
);
