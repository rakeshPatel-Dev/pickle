-- Server push: Postgres triggers call the send-push Edge Function through pg_net.
-- The URL and shared secret live in private.app_config (never exposed through PostgREST).

create extension if not exists pg_net with schema extensions;

create or replace function private.push_notification()
returns trigger
language plpgsql
security definer
set search_path = private, public, extensions, net, pg_temp
as $$
declare
    v_url text;
    v_secret text;
begin
    select value into v_url from private.app_config where key = 'push_function_url';
    select value into v_secret from private.app_config where key = 'push_function_secret';
    if coalesce(v_url, '') = '' or coalesce(v_secret, '') = '' then
        return new;
    end if;

    perform net.http_post(
        url := v_url,
        body := jsonb_build_object(
            'table', TG_TABLE_NAME,
            'op', TG_OP,
            'record', to_jsonb(new)
        ),
        headers := jsonb_build_object(
            'Content-Type', 'application/json',
            'x-pickle-secret', v_secret
        ),
        timeout_milliseconds := 5000
    );
    return new;
end;
$$;
revoke all on function private.push_notification() from public, anon, authenticated;

drop trigger if exists pickle_push_message on public.messages;
create trigger pickle_push_message
    after insert on public.messages
    for each row execute function private.push_notification();

drop trigger if exists pickle_push_invitation on public.meal_invitations;
create trigger pickle_push_invitation
    after insert on public.meal_invitations
    for each row execute function private.push_notification();

drop trigger if exists pickle_push_response on public.invitation_responses;
create trigger pickle_push_response
    after insert or update on public.invitation_responses
    for each row execute function private.push_notification();