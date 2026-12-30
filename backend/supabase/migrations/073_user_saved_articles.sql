-- Saved articles belong to the reader's account, not just the device.
--
-- Until now a bookmark lived only in the phone's local Room database, so
-- a new phone (or a reinstall) lost every save. This table mirrors the
-- local one server-side, keyed by the account: the app reads the account's
-- saves at sign-in, pushes any guest saves made on the device up once,
-- and writes every later save/unsave through. The local table stays as
-- the offline cache; this one is the truth that follows the reader.
--
-- Additive and safe to run again.

begin;

create table if not exists public.user_saved_articles (
  user_id uuid not null references auth.users (id) on delete cascade,
  article_id uuid not null references public.blogs (id) on delete cascade,
  created_at timestamptz not null default timezone('utc', now()),
  primary key (user_id, article_id)
);

create index if not exists user_saved_articles_user_created_idx
  on public.user_saved_articles (user_id, created_at desc);

alter table public.user_saved_articles enable row level security;

drop policy if exists user_saved_select_own on public.user_saved_articles;
create policy user_saved_select_own
  on public.user_saved_articles for select to authenticated
  using (user_id = auth.uid());

drop policy if exists user_saved_insert_own on public.user_saved_articles;
create policy user_saved_insert_own
  on public.user_saved_articles for insert to authenticated
  with check (user_id = auth.uid());

drop policy if exists user_saved_delete_own on public.user_saved_articles;
create policy user_saved_delete_own
  on public.user_saved_articles for delete to authenticated
  using (user_id = auth.uid());

grant select, insert, delete on public.user_saved_articles to authenticated;

notify pgrst, 'reload schema';

commit;
