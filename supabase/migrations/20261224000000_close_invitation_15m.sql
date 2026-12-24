-- Shorter 15-minute invite window and let the sender close their own invite early.

alter table public.meal_invitations
    alter column expires_at set default (now() + interval '15 minutes');

create or replace function public.close_invitation(p_invitation uuid)
returns void
language plpgsql
security definer
set search_path = public, auth, pg_temp
as $$
begin
    update public.meal_invitations
    set expires_at = now()
    where id = p_invitation and sender_id = auth.uid();
end;
$$;
revoke all on function public.close_invitation(uuid) from public, anon;
grant execute on function public.close_invitation(uuid) to authenticated;
