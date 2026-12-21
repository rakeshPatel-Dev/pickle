-- Private Realtime channels: only conversation members may join or broadcast on
-- "conversation:<uuid>" topics (used for typing indicators).

do $$
begin
    if not (
        select c.relrowsecurity
        from pg_class c
        join pg_namespace n on n.oid = c.relnamespace
        where n.nspname = 'realtime' and c.relname = 'messages'
    ) then
        execute 'alter table realtime.messages enable row level security';
    end if;
end $$;

drop policy if exists realtime_conversation_topics_read on realtime.messages;
create policy realtime_conversation_topics_read on realtime.messages
for select to authenticated
using (
    case
        when realtime.topic() ~ '^conversation:[0-9a-fA-F-]{36}$'
            then public.is_conversation_member(substring(realtime.topic() from 14)::uuid)
        else false
    end
);

drop policy if exists realtime_conversation_topics_write on realtime.messages;
create policy realtime_conversation_topics_write on realtime.messages
for insert to authenticated
with check (
    case
        when realtime.topic() ~ '^conversation:[0-9a-fA-F-]{36}$'
            then public.is_conversation_member(substring(realtime.topic() from 14)::uuid)
        else false
    end
);