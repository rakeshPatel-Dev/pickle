-- Allow tea plans alongside breakfast, lunch and dinner.

alter table public.meal_invitations drop constraint if exists meal_invitations_meal_type_check;
alter table public.meal_invitations add constraint meal_invitations_meal_type_check
    check (meal_type in ('breakfast', 'lunch', 'dinner', 'tea'));
