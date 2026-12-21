-- Presence: let any authenticated user join the shared online-status channel.
-- The channel topic is fixed so this policy cannot be reused for arbitrary topics.

drop policy if exists realtime_presence_read on realtime.messages;
create policy realtime_presence_read on realtime.messages
for select to authenticated
using (realtime.topic() = 'pickle-presence');

drop policy if exists realtime_presence_write on realtime.messages;
create policy realtime_presence_write on realtime.messages
for insert to authenticated
with check (realtime.topic() = 'pickle-presence');
