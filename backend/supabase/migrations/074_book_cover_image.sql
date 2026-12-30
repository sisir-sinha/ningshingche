-- A submitted book may carry its cover picture (owner's add-book flow).
--
-- pdf_books already has an `image` column (the cover the library shows);
-- reader_book_submissions did not, so a reader's cover had nowhere to go
-- and approval published a book with no picture. This adds the column to
-- the submission, teaches submit_reader_book to take it (p_image, a new
-- eleven-argument signature replacing the ten-argument one) and teaches
-- dashboard_review_book to carry it into pdf_books.image on approval.
--
-- Additive and safe to run again.

begin;

alter table public.reader_book_submissions
  add column if not exists image text not null default '';

alter table public.pdf_books
  add column if not exists image text not null default '';

drop function if exists public.submit_reader_book(
  uuid, text, text, text, text, date, integer, numeric, text, text
);

create function public.submit_reader_book(
  p_id uuid, p_title text, p_author text, p_edition text,
  p_category text, p_date date, p_pages integer, p_size_mb numeric,
  p_description text, p_link text, p_image text default ''
)
returns uuid
language plpgsql
security definer
set search_path = pg_catalog, public
as $$
declare me uuid := auth.uid(); profile_row public.profiles; existing public.reader_book_submissions;
begin
  if me is null then raise exception 'Sign in required' using errcode='42501'; end if;
  if public.moderation_restricted(me,'publishing') then
    raise exception 'Publishing is restricted' using errcode='42501'; end if;
  select * into profile_row from public.profiles where id=me;
  if profile_row.id is null or btrim(coalesce(profile_row.first_name,''))='' or
     btrim(coalesce(profile_row.last_name,''))='' or btrim(coalesce(profile_row.avatar_url,''))='' or
     btrim(coalesce(profile_row.about,''))='' or btrim(coalesce(profile_row.phone,''))='' or
     btrim(coalesce(profile_row.address,''))='' or btrim(coalesce(profile_row.designation,''))='' then
    raise exception 'Complete your profile' using errcode='42501',hint='profile_required'; end if;
  if p_id is null or length(btrim(coalesce(p_title,''))) not between 1 and 250 or
     length(coalesce(p_author,''))>250 or length(coalesce(p_edition,''))>200 or
     length(coalesce(p_category,''))>200 or length(coalesce(p_description,''))>10000 or
     coalesce(p_pages,0) not between 0 and 1000000 or coalesce(p_size_mb,0) not between 0 and 999999 or
     length(coalesce(p_link,''))>2048 or
     coalesce(p_link,'') !~ '^https://(upload[.]satoru[.]click/files/|i[.]ibb[.]co/)[A-Za-z0-9_./-]+$' or
     length(coalesce(p_image,''))>2048 or
     (coalesce(p_image,'')<>'' and coalesce(p_image,'') !~ '^https://i[.]ibb[.]co/[A-Za-z0-9_./-]+$') then
    raise exception 'Invalid book details' using errcode='22023'; end if;
  insert into public.reader_book_submissions(id,user_id,title,author_or_editor,edition,category,
    book_published_date,page_count,file_size_mb,description,link,image)
  values(p_id,me,btrim(p_title),btrim(coalesce(p_author,'')),btrim(coalesce(p_edition,'')),
    btrim(coalesce(p_category,'')),p_date,coalesce(p_pages,0),coalesce(p_size_mb,0),
    btrim(coalesce(p_description,'')),p_link,btrim(coalesce(p_image,''))) on conflict(id) do nothing;
  select * into existing from public.reader_book_submissions where id=p_id;
  if existing.user_id is distinct from me or existing.title is distinct from btrim(p_title) or
     existing.link is distinct from p_link or existing.author_or_editor is distinct from btrim(coalesce(p_author,'')) or
     existing.edition is distinct from btrim(coalesce(p_edition,'')) or existing.category is distinct from btrim(coalesce(p_category,'')) or
     existing.book_published_date is distinct from p_date or existing.page_count is distinct from coalesce(p_pages,0) or
     existing.file_size_mb is distinct from coalesce(p_size_mb,0) or existing.description is distinct from btrim(coalesce(p_description,'')) or
     existing.image is distinct from btrim(coalesce(p_image,'')) then
    raise exception 'Submission id already in use' using errcode='23505'; end if;
  return p_id;
end $$;

revoke all on function public.submit_reader_book(
  uuid,text,text,text,text,date,integer,numeric,text,text,text
) from public, anon;
grant execute on function public.submit_reader_book(
  uuid,text,text,text,text,date,integer,numeric,text,text,text
) to authenticated;

create or replace function public.dashboard_review_book(p_id uuid, p_action text)
returns uuid
language plpgsql
security definer
set search_path = pg_catalog, public
as $$
declare actor uuid := public.dashboard_current_user_id(); item public.reader_book_submissions; book_id uuid;
begin
  if actor is null or not coalesce(public.dashboard_has_permission('books'), false) then
    raise exception 'Books permission required' using errcode='42501';
  end if;
  if p_action is null or p_action not in ('approve','reject') then
    raise exception 'Invalid action' using errcode='22023';
  end if;
  select * into item from public.reader_book_submissions where id = p_id for update;
  if item.id is null then raise exception 'Submission not found' using errcode='22023'; end if;
  if item.status <> 'Pending' then raise exception 'Already reviewed' using errcode='22023'; end if;
  if p_action = 'approve' then
    insert into public.pdf_books(title, author_or_editor, edition, category, book_published_date,
        page_count, file_size_mb, description, link, image, file_provider)
      values(item.title, item.author_or_editor, item.edition, item.category, item.book_published_date,
        item.page_count, item.file_size_mb, item.description, item.link, item.image, 'url')
      returning id into book_id;
  end if;
  update public.reader_book_submissions
    set status = case when p_action = 'approve' then 'Published' else 'Rejected' end,
        published_book_id = book_id, reviewed_by = actor, reviewed_at = now()
    where id = p_id;
  return book_id;
end $$;

revoke all on function public.dashboard_review_book(uuid, text) from public;
grant execute on function public.dashboard_review_book(uuid, text) to anon, authenticated;

notify pgrst, 'reload schema';

commit;
