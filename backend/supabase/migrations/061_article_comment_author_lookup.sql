-- 060's comment trigger looked the article's author up in submitted_blogs,
-- but comments.blog_id references the published blogs table (the same table
-- sync_comment_blog_title reads). Point the lookup at blogs.author_id.
begin;

create or replace function public.notify_article_comment_live()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  article_author uuid;
  article_title text;
begin
  if new.status <> 'Publish' then
    return new;
  end if;
  select b.author_id, b.title into article_author, article_title
    from public.blogs b
   where b.id = new.blog_id;
  if tg_op = 'INSERT' or old.status <> 'Publish' then
    perform public.insert_live_notification(
      article_author, new.user_id, 'article_comment',
      'নতুন মন্তব্য: ' || left(coalesce(article_title, ''), 100),
      left(coalesce(new.content, ''), 160),
      new.blog_id::text || ':' || new.id::text,
      new.blog_id::text, new.id::text);
  elsif new.content is distinct from old.content then
    perform public.insert_live_notification(
      article_author, new.user_id, 'article_comment_edited',
      'মন্তব্য সম্পাদনা: ' || left(coalesce(article_title, ''), 100),
      left(coalesce(new.content, ''), 160),
      new.blog_id::text || ':' || new.id::text
        || ':e' || coalesce(extract(epoch from new.updated_at), extract(epoch from timezone('utc', now())))::bigint,
      new.blog_id::text, new.id::text);
  end if;
  return new;
end;
$$;

notify pgrst, 'reload schema';

commit;
