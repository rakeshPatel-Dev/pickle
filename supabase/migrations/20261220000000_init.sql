-- Pickle initial schema, RPCs and RLS
-- Trimmed v1: profiles, conversations, messages, meal invitations + responses, device tokens.

create schema if not exists private;
revoke all on schema private from public, anon, authenticated;

-- Static invite code lives in the private schema (never exposed through PostgREST).
create table if not exists private.app_config (
    key text primary key,
    value text not null
);
insert into private.app_config (key, value)
values ('invite_code', 'PICKLE2026')
on conflict (key) do nothing;

-- ---------------------------------------------------------------------------
-- Registration enforcement (auth.users triggers)
-- ---------------------------------------------------------------------------

create or replace function private.before_auth_user_insert()
returns trigger
language plpgsql
security definer
set search_path = private, public, auth, pg_temp
as $$
declare
    v_code text;
    v_username text;
    v_count int;
begin
    select count(*) into v_count from auth.users where deleted_at is null;
    if v_count >= 5 then
        raise exception 'USER_LIMIT_REACHED' using errcode = 'check_violation';
    end if;

    select value into v_code from private.app_config where key = 'invite_code';
    if coalesce(new.raw_user_meta_data ->> 'invite_code', '') <> coalesce(v_code, '') then
        raise exception 'INVALID_INVITE_CODE' using errcode = 'check_violation';
    end if;

    v_username := lower(trim(coalesce(new.raw_user_meta_data ->> 'username', '')));
    if v_username !~ '^[a-z0-9_]{3,20}$' then
        raise exception 'INVALID_USERNAME' using errcode = 'check_violation';
    end if;
    if exists (select 1 from public.profiles where username = v_username) then
        raise exception 'USERNAME_TAKEN' using errcode = 'unique_violation';
    end if;

    new.email_confirmed_at := coalesce(new.email_confirmed_at, now());
    new.raw_user_meta_data :=
        coalesce(new.raw_user_meta_data, '{}'::jsonb)
        || jsonb_build_object('username', v_username);
    return new;
end;
$$;

drop trigger if exists pickle_before_auth_user_insert on auth.users;
create trigger pickle_before_auth_user_insert
    before insert on auth.users
    for each row execute function private.before_auth_user_insert();

-- ---------------------------------------------------------------------------
-- Tables
-- ---------------------------------------------------------------------------

create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    username text not null unique check (username ~ '^[a-z0-9_]{3,20}$'),
    display_name text not null check (char_length(display_name) between 1 and 40),
    created_at timestamptz not null default now(),
    last_active_at timestamptz not null default now()
);

create or replace function private.after_auth_user_insert()
returns trigger
language plpgsql
security definer
set search_path = private, public, auth, pg_temp
as $$
declare
    v_username text;
    v_display text;
begin
    v_username := lower(trim(coalesce(new.raw_user_meta_data ->> 'username', '')));
    v_display := trim(coalesce(new.raw_user_meta_data ->> 'display_name', ''));
    if v_display = '' then
        v_display := v_username;
    end if;
    if char_length(v_display) > 40 then
        v_display := left(v_display, 40);
    end if;

    insert into public.profiles (id, username, display_name)
    values (new.id, v_username, v_display)
    on conflict (id) do nothing;
    return new;
end;
$$;

drop trigger if exists pickle_after_auth_user_insert on auth.users;
create trigger pickle_after_auth_user_insert
    after insert on auth.users
    for each row execute function private.after_auth_user_insert();

create table if not exists public.conversations (
    id uuid primary key default gen_random_uuid(),
    type text not null check (type in ('direct', 'group')),
    name text check (char_length(name) <= 60),
    direct_key text unique,
    created_by uuid references public.profiles(id) on delete set null,
    created_at timestamptz not null default now()
);

create table if not exists public.conversation_members (
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    joined_at timestamptz not null default now(),
    primary key (conversation_id, user_id)
);

create table if not exists public.messages (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    sender_id uuid not null references public.profiles(id) on delete cascade,
    body text not null check (char_length(body) between 1 and 4000),
    created_at timestamptz not null default now()
);
create index if not exists messages_conversation_created_idx
    on public.messages (conversation_id, created_at desc);

create table if not exists public.meal_invitations (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    sender_id uuid not null references public.profiles(id) on delete cascade,
    meal_type text not null check (meal_type in ('breakfast', 'lunch', 'dinner')),
    scheduled_for timestamptz,
    expires_at timestamptz not null default (now() + interval '20 minutes'),
    created_at timestamptz not null default now()
);
create index if not exists meal_invitations_conversation_created_idx
    on public.meal_invitations (conversation_id, created_at desc);

create table if not exists public.invitation_responses (
    invitation_id uuid not null references public.meal_invitations(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    response text not null check (response in ('going', 'maybe', 'not_going', 'wait_for_me')),
    updated_at timestamptz not null default now(),
    primary key (invitation_id, user_id)
);

create table if not exists public.device_tokens (
    user_id uuid primary key references public.profiles(id) on delete cascade,
    token text not null,
    updated_at timestamptz not null default now()
);

-- ---------------------------------------------------------------------------
-- Server-side guards
-- ---------------------------------------------------------------------------

create or replace function private.guard_invitation_response()
returns trigger
language plpgsql
security definer
set search_path = private, public, pg_temp
as $$
declare
    v_expires timestamptz;
begin
    select expires_at into v_expires from public.meal_invitations where id = new.invitation_id;
    if v_expires is null or v_expires <= now() then
        raise exception 'INVITATION_EXPIRED' using errcode = 'check_violation';
    end if;
    new.updated_at := now();
    return new;
end;
$$;

drop trigger if exists pickle_guard_invitation_response on public.invitation_responses;
create trigger pickle_guard_invitation_response
    before insert or update on public.invitation_responses
    for each row execute function private.guard_invitation_response();

-- ---------------------------------------------------------------------------
-- Membership helper + RPCs
-- ---------------------------------------------------------------------------

create or replace function public.is_conversation_member(p_conversation uuid)
returns boolean
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select exists (
        select 1 from public.conversation_members
        where conversation_id = p_conversation and user_id = auth.uid()
    );
$$;
revoke all on function public.is_conversation_member(uuid) from public, anon;
grant execute on function public.is_conversation_member(uuid) to authenticated;

create or replace function public.get_or_create_direct(p_other uuid)
returns uuid
language plpgsql
security definer
set search_path = public, auth, pg_temp
as $$
declare
    v_me uuid := auth.uid();
    v_key text;
    v_id uuid;
begin
    if v_me is null then
        raise exception 'NOT_AUTHENTICATED' using errcode = 'check_violation';
    end if;
    if p_other is null or p_other = v_me then
        raise exception 'INVALID_RECIPIENT' using errcode = 'check_violation';
    end if;
    if not exists (select 1 from public.profiles where id = p_other) then
        raise exception 'PROFILE_NOT_FOUND' using errcode = 'check_violation';
    end if;

    v_key := least(v_me::text, p_other::text) || '_' || greatest(v_me::text, p_other::text);

    insert into public.conversations (type, direct_key, created_by)
    values ('direct', v_key, v_me)
    on conflict (direct_key) do nothing;

    select id into v_id from public.conversations where direct_key = v_key;

    insert into public.conversation_members (conversation_id, user_id)
    values (v_id, v_me), (v_id, p_other)
    on conflict do nothing;

    return v_id;
end;
$$;
revoke all on function public.get_or_create_direct(uuid) from public, anon;
grant execute on function public.get_or_create_direct(uuid) to authenticated;

create or replace function public.create_group(p_name text, p_members uuid[])
returns uuid
language plpgsql
security definer
set search_path = public, auth, pg_temp
as $$
declare
    v_me uuid := auth.uid();
    v_id uuid;
    v_name text := trim(coalesce(p_name, ''));
    v_member uuid;
begin
    if v_me is null then
        raise exception 'NOT_AUTHENTICATED' using errcode = 'check_violation';
    end if;
    if v_name = '' or char_length(v_name) > 60 then
        raise exception 'INVALID_GROUP_NAME' using errcode = 'check_violation';
    end if;

    insert into public.conversations (type, name, created_by)
    values ('group', v_name, v_me)
    returning id into v_id;

    insert into public.conversation_members (conversation_id, user_id)
    values (v_id, v_me)
    on conflict do nothing;

    foreach v_member in array coalesce(p_members, array[]::uuid[]) loop
        if v_member <> v_me and exists (select 1 from public.profiles where id = v_member) then
            insert into public.conversation_members (conversation_id, user_id)
            values (v_id, v_member)
            on conflict do nothing;
        end if;
    end loop;

    return v_id;
end;
$$;
revoke all on function public.create_group(text, uuid[]) from public, anon;
grant execute on function public.create_group(text, uuid[]) to authenticated;

create or replace function public.add_group_member(p_conversation uuid, p_user uuid)
returns void
language plpgsql
security definer
set search_path = public, auth, pg_temp
as $$
begin
    if not public.is_conversation_member(p_conversation) then
        raise exception 'NOT_A_MEMBER' using errcode = 'check_violation';
    end if;
    if not exists (select 1 from public.conversations where id = p_conversation and type = 'group') then
        raise exception 'NOT_A_GROUP' using errcode = 'check_violation';
    end if;
    if not exists (select 1 from public.profiles where id = p_user) then
        raise exception 'PROFILE_NOT_FOUND' using errcode = 'check_violation';
    end if;
    insert into public.conversation_members (conversation_id, user_id)
    values (p_conversation, p_user)
    on conflict do nothing;
end;
$$;
revoke all on function public.add_group_member(uuid, uuid) from public, anon;
grant execute on function public.add_group_member(uuid, uuid) to authenticated;

create or replace function public.remove_group_member(p_conversation uuid, p_user uuid)
returns void
language plpgsql
security definer
set search_path = public, auth, pg_temp
as $$
begin
    if not public.is_conversation_member(p_conversation) then
        raise exception 'NOT_A_MEMBER' using errcode = 'check_violation';
    end if;
    if not exists (select 1 from public.conversations where id = p_conversation and type = 'group') then
        raise exception 'NOT_A_GROUP' using errcode = 'check_violation';
    end if;
    delete from public.conversation_members
    where conversation_id = p_conversation and user_id = p_user;
end;
$$;
revoke all on function public.remove_group_member(uuid, uuid) from public, anon;
grant execute on function public.remove_group_member(uuid, uuid) to authenticated;

-- ---------------------------------------------------------------------------
-- RLS
-- ---------------------------------------------------------------------------

alter table public.profiles enable row level security;
alter table public.conversations enable row level security;
alter table public.conversation_members enable row level security;
alter table public.messages enable row level security;
alter table public.meal_invitations enable row level security;
alter table public.invitation_responses enable row level security;
alter table public.device_tokens enable row level security;

-- profiles: all authenticated users can discover each other; edit only self.
create policy profiles_select on public.profiles
    for select to authenticated using (true);
create policy profiles_update_own on public.profiles
    for update to authenticated using (id = auth.uid()) with check (id = auth.uid());

-- conversations: visible to members; groups can be created directly, renamed by members.
create policy conversations_select on public.conversations
    for select to authenticated using (public.is_conversation_member(id));
create policy conversations_insert_group on public.conversations
    for insert to authenticated with check (type = 'group' and created_by = auth.uid());
create policy conversations_update_member on public.conversations
    for update to authenticated using (public.is_conversation_member(id))
    with check (public.is_conversation_member(id));

-- conversation_members: visible to members; self-join allowed for direct creation; leave/remove.
create policy members_select on public.conversation_members
    for select to authenticated using (public.is_conversation_member(conversation_id));
create policy members_insert_self on public.conversation_members
    for insert to authenticated with check (user_id = auth.uid());
create policy members_delete on public.conversation_members
    for delete to authenticated using (
        user_id = auth.uid() or public.is_conversation_member(conversation_id)
    );

-- messages: members only, immutable.
create policy messages_select on public.messages
    for select to authenticated using (public.is_conversation_member(conversation_id));
create policy messages_insert on public.messages
    for insert to authenticated with check (
        sender_id = auth.uid() and public.is_conversation_member(conversation_id)
    );

-- meal invitations: members only, immutable (expiry enforced by trigger + response policy).
create policy invitations_select on public.meal_invitations
    for select to authenticated using (public.is_conversation_member(conversation_id));
create policy invitations_insert on public.meal_invitations
    for insert to authenticated with check (
        sender_id = auth.uid() and public.is_conversation_member(conversation_id)
    );

-- invitation responses: members only, own response only, only before expiry.
create policy responses_select on public.invitation_responses
    for select to authenticated using (
        exists (
            select 1 from public.meal_invitations mi
            where mi.id = invitation_id and public.is_conversation_member(mi.conversation_id)
        )
    );
create policy responses_insert on public.invitation_responses
    for insert to authenticated with check (
        user_id = auth.uid() and exists (
            select 1 from public.meal_invitations mi
            where mi.id = invitation_id
              and public.is_conversation_member(mi.conversation_id)
              and mi.expires_at > now()
        )
    );
create policy responses_update on public.invitation_responses
    for update to authenticated using (
        user_id = auth.uid() and exists (
            select 1 from public.meal_invitations mi
            where mi.id = invitation_id
              and public.is_conversation_member(mi.conversation_id)
              and mi.expires_at > now()
        )
    ) with check (
        user_id = auth.uid() and exists (
            select 1 from public.meal_invitations mi
            where mi.id = invitation_id
              and public.is_conversation_member(mi.conversation_id)
              and mi.expires_at > now()
        )
    );

-- device_tokens: own row only.
create policy tokens_select on public.device_tokens
    for select to authenticated using (user_id = auth.uid());
create policy tokens_insert on public.device_tokens
    for insert to authenticated with check (user_id = auth.uid());
create policy tokens_update on public.device_tokens
    for update to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy tokens_delete on public.device_tokens
    for delete to authenticated using (user_id = auth.uid());

-- ---------------------------------------------------------------------------
-- Privileges + Realtime
-- ---------------------------------------------------------------------------

grant usage on schema public to authenticated, anon;
grant select, insert, update, delete on all tables in schema public to authenticated;

do $$
begin
    if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
        begin alter publication supabase_realtime add table public.messages; exception when duplicate_object then null; end;
        begin alter publication supabase_realtime add table public.meal_invitations; exception when duplicate_object then null; end;
        begin alter publication supabase_realtime add table public.invitation_responses; exception when duplicate_object then null; end;
        begin alter publication supabase_realtime add table public.conversations; exception when duplicate_object then null; end;
        begin alter publication supabase_realtime add table public.conversation_members; exception when duplicate_object then null; end;
    end if;
end $$;

-- Full replica identity so Realtime can evaluate RLS on UPDATE/DELETE events.
alter table public.profiles replica identity full;
alter table public.conversations replica identity full;
alter table public.conversation_members replica identity full;
alter table public.messages replica identity full;
alter table public.meal_invitations replica identity full;
alter table public.invitation_responses replica identity full;
