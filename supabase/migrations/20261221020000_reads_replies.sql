-- Read state per conversation member + reply threading on messages.

alter table public.conversation_members
    add column if not exists last_read_at timestamptz not null default now();

alter table public.messages
    add column if not exists reply_to_id uuid references public.messages(id) on delete set null;

create or replace function public.mark_conversation_read(p_conversation uuid)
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
    set last_read_at = now()
    where conversation_id = p_conversation and user_id = auth.uid();
end;
$$;
revoke all on function public.mark_conversation_read(uuid) from public, anon;
grant execute on function public.mark_conversation_read(uuid) to authenticated;
