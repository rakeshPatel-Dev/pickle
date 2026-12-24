-- Per-user muted conversations: suppresses local notifications and server push
-- for that conversation without leaving it.

alter table public.conversation_members
    add column if not exists muted boolean not null default false;

create or replace function public.set_conversation_muted(p_conversation uuid, p_muted boolean)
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
    set muted = coalesce(p_muted, false)
    where conversation_id = p_conversation and user_id = auth.uid();
end;
$$;
revoke all on function public.set_conversation_muted(uuid, boolean) from public, anon;
grant execute on function public.set_conversation_muted(uuid, boolean) to authenticated;
