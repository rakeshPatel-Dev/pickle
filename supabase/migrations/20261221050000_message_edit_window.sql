-- Limit body edits to the same 2-minute window the chat groups messages by,
-- so an edit can never move a bubble into a different group. Deletes stay allowed.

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
        if old.created_at < now() - interval '2 minutes' then
            raise exception 'EDIT_WINDOW_EXPIRED' using errcode = 'check_violation';
        end if;
        new.body := trim(new.body);
        if char_length(new.body) < 1 or char_length(new.body) > 4000 then
            raise exception 'INVALID_MESSAGE_BODY' using errcode = 'check_violation';
        end if;
        new.edited_at := now();
    end if;

    return new;
end;
$$;