-- Ejecutar una sola vez en Supabase > SQL Editor.
-- Crea el perfil complementario para usuarios autenticados con Google.

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  email text not null,
  first_name text not null default '',
  last_name text not null default '',
  role text not null check (role in ('ROLE_TENANT', 'ROLE_OWNER')),
  phone text not null check (phone ~ '^[0-9]{9}$'),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

alter table public.profiles enable row level security;

grant select, insert, update on public.profiles to authenticated;

drop policy if exists "profiles_select_own" on public.profiles;
create policy "profiles_select_own"
on public.profiles for select
to authenticated
using ((select auth.uid()) = id);

drop policy if exists "profiles_insert_own" on public.profiles;
create policy "profiles_insert_own"
on public.profiles for insert
to authenticated
with check ((select auth.uid()) = id);

drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own"
on public.profiles for update
to authenticated
using ((select auth.uid()) = id)
with check ((select auth.uid()) = id);

create or replace function public.set_profiles_updated_at()
returns trigger
language plpgsql
security invoker
set search_path = ''
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

drop trigger if exists profiles_set_updated_at on public.profiles;
create trigger profiles_set_updated_at
before update on public.profiles
for each row execute function public.set_profiles_updated_at();

-- Recupera perfiles de cuentas que ya existían en RoomiGo antes de activar
-- Supabase Auth. La relación se hace por correo verificado, nunca por ID.
insert into public.profiles (id, email, first_name, last_name, role, phone)
select
  au.id,
  lower(au.email),
  ru.first_name,
  ru.last_name,
  rr.name,
  regexp_replace(ru.phone, '[^0-9]', '', 'g')
from auth.users au
join public.users ru on lower(ru.email) = lower(au.email)
join public.roles rr on rr.id = ru.role_id
where rr.name in ('ROLE_TENANT', 'ROLE_OWNER')
  and regexp_replace(coalesce(ru.phone, ''), '[^0-9]', '', 'g') ~ '^[0-9]{9}$'
on conflict (id) do update set
  email = excluded.email,
  first_name = excluded.first_name,
  last_name = excluded.last_name,
  role = excluded.role,
  phone = excluded.phone,
  updated_at = now();
