-- Per-user hidden/archived conversations so deleting a chat from the home list
-- only affects the caller. New messages or invitations bring the chat back.

alter table public.conversation_members
    add column if not exists hidden_at timestamptz;

create or replace function public.hide_conversation(p_conversation uuid)
returns void
language plpgsql
security definer
set search_path = public, auth, pg_temp
as $$
begin
    if not exists (
        select 1 from public.conversation_members
        where conversation_id = p_conversation and user_id = auth.uid()
    ) then
        raise exception 'NOT_A_MEMBER' using errcode = 'check_violation';
    end if;
    update public.conversation_members
    set hidden_at = now()
    where conversation_id = p_conversation and user_id = auth.uid();
end;
$$;
revoke all on function public.hide_conversation(uuid) from public, anon;
grant execute on function public.hide_conversation(uuid) to authenticated;
