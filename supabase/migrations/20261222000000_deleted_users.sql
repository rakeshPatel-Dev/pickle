-- Preserve identity and history of deleted accounts instead of cascading them away.

create table if not exists public.deleted_users (
    user_id uuid primary key,
    username text not null,
    display_name text not null,
    deleted_at timestamptz not null default now()
);

alter table public.deleted_users enable row level security;

drop policy if exists deleted_users_select on public.deleted_users;
create policy deleted_users_select on public.deleted_users
    for select to authenticated using (true);

grant select on public.deleted_users to authenticated;

create or replace function private.archive_deleted_profile()
returns trigger
language plpgsql
security definer
set search_path = private, public, pg_temp
as $$
begin
    insert into public.deleted_users (user_id, username, display_name, deleted_at)
    values (old.id, old.username, old.display_name, now())
    on conflict (user_id) do update
        set username = excluded.username,
            display_name = excluded.display_name,
            deleted_at = excluded.deleted_at;
    return old;
end;
$$;
revoke all on function private.archive_deleted_profile() from public, anon, authenticated;

drop trigger if exists pickle_archive_deleted_profile on public.profiles;
create trigger pickle_archive_deleted_profile
    before delete on public.profiles
    for each row execute function private.archive_deleted_profile();

-- Keep messages, invitations, responses and memberships after the account is deleted.
alter table public.messages drop constraint if exists messages_sender_id_fkey;
alter table public.conversation_members drop constraint if exists conversation_members_user_id_fkey;
alter table public.meal_invitations drop constraint if exists meal_invitations_sender_id_fkey;
alter table public.invitation_responses drop constraint if exists invitation_responses_user_id_fkey;
