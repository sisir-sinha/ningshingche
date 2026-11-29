-- Disposable fixture only: app-local consent has no server-side record.
reset role;
select set_config('test.moderator','no',false);
insert into auth.users(id) values ('77777777-7777-4777-8777-777777777777');
insert into public.profiles(id,first_name,last_name,name,avatar_url,about,phone,address,facebook_id,designation,email)
values ('77777777-7777-4777-8777-777777777777','A','B','A B','image','about','phone','address','','Writer','a@example.test');
set role authenticated;
select set_config('request.jwt.claim.sub','77777777-7777-4777-8777-777777777777',false);
do $$ declare r public.submitted_blogs; begin
  if public.has_accepted_current_terms() then raise exception 'fixture unexpectedly has server acceptance'; end if;
  select * into r from public.submit_reader_article('99999999-9999-4999-8999-999999999995','Local terms','Body');
  if r.user_id <> auth.uid() or r.status <> 'Pending' then raise exception 'article author/status guard lost'; end if;
  if not public.reader_book_submission_ready() then raise exception 'book preflight failed'; end if;
  perform public.submit_reader_book('99999999-9999-4999-8999-999999999996','Book','','','',null,0,0,'','https://upload.satoru.click/files/test.pdf');
  begin
    insert into public.music_tracks(id,user_id) values ('99999999-9999-4999-8999-999999999997','11111111-1111-1111-1111-111111111111');
    raise exception 'author spoof accepted';
  exception when insufficient_privilege then null; end;
end $$;
reset role;
insert into public.moderation_account_events(request_id,target_user_id,moderator_id,action,reason,previous_status,new_status,expires_at)
values(gen_random_uuid(),'77777777-7777-4777-8777-777777777777','aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa','restrict_publishing','fixture','none','active',now()+interval '1 hour');
set role authenticated;
do $$ begin
  begin perform public.submit_reader_article('99999999-9999-4999-8999-999999999998','Restricted','Body'); raise exception 'article restriction bypass'; exception when insufficient_privilege then null; end;
  begin perform public.reader_book_submission_ready(); raise exception 'book restriction bypass'; exception when insufficient_privilege then null; end;
  begin insert into public.music_tracks(id,user_id) values ('99999999-9999-4999-8999-999999999999',auth.uid()); raise exception 'music restriction bypass'; exception when insufficient_privilege then null; end;
end $$;
reset role;
