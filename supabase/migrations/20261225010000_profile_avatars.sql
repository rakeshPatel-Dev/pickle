-- Preset illustrated avatars. Null means fall back to initials + colour.
alter table public.profiles add column if not exists avatar text;
alter table public.profiles drop constraint if exists profiles_avatar_check;
alter table public.profiles add constraint profiles_avatar_check
    check (avatar is null or avatar in (
        'pickle', 'cat', 'panda', 'robot', 'duck', 'owl', 'frog', 'penguin', 'mailbot'
    ));

update public.profiles
set avatar = 'mailbot'
where username = 'mailbot' and avatar is null;
