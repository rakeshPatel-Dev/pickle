-- Message edit/delete (own messages only) + auto-delete empty groups.

alter table public.messages add column if not exists edited_at timestamptz;
alter table public.messages add column if not exists deleted_at timestamptz;

alter table public.messages drop constraint if exists messages_body_check;
alter table public.messages add constraint messages_body_check
    check (deleted_at is not null or char_length(body) between 1 and 4000);

create or replace function private.guard_message_update()
returns trigger
language plpgsql
security definer
set search_path = private, public, auth, pg_temp
as $$
begin
    if auth.uid() is not null and auth.uid() <> old.sender_id then
        raise exception 'NOT_MESSAGE_SENDER' using errcode = 'check_violation';
    end if;
    if new.conversation_id <> old.conversation_id
        or new.sender_id <> old.sender_id
        or new.created_at <> old.created_at then
        raise exception 'IMMUTABLE_MESSAGE_FIELD' using errcode = 'check_violation';
    end if;

    if old.deleted_at is not null then
        raise exception 'MESSAGE_DELETED' using errcode = 'check_violation';
    end if;

    if new.deleted_at is not null and old.deleted_at is null then
        new.body := '';
        new.deleted_at := now();
        new.edited_at := old.edited_at;
    elsif new.body is distinct from old.body then
        new.body := trim(new.body);
        if char_length(new.body) < 1 or char_length(new.body) > 4000 then
            raise exception 'INVALID_MESSAGE_BODY' using errcode = 'check_violation';
        end if;
        new.edited_at := now();
    end if;

    return new;
end;
$$;

drop trigger if exists pickle_guard_message_update on public.messages;
create trigger pickle_guard_message_update
    before update on public.messages
    for each row execute function private.guard_message_update();

drop policy if exists messages_update_own on public.messages;
create policy messages_update_own on public.messages
    for update to authenticated
    using (sender_id = auth.uid() and public.is_conversation_member(conversation_id))
    with check (sender_id = auth.uid() and public.is_conversation_member(conversation_id));

-- Remove groups that have no members left (last member leaving / account deletion).
create or replace function private.cleanup_empty_conversation()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    if not exists (
        select 1 from public.conversation_members where conversation_id = old.conversation_id
    ) then
        delete from public.conversations
        where id = old.conversation_id and type = 'group';
    end if;
    return old;
end;
$$;

drop trigger if exists pickle_cleanup_empty_conversation on public.conversation_members;
create trigger pickle_cleanup_empty_conversation
    after delete on public.conversation_members
    for each row execute function private.cleanup_empty_conversation();
