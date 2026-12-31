(function () {
  'use strict';

  // Browser-safe login configuration. No credentials or CMS routes are stored here.
  window.NC_CONFIG = Object.freeze({
    app: Object.freeze({
      name: 'Ningshing Che',
      version: '1.1',
      websiteUrl: 'https://ningshingche.com',
      locale: 'en-BD',
      timeZone: 'Asia/Dhaka',
      sessionHours: 8,
      rememberedSessionDays: 7,
      defaultTheme: 'dark',
      requestTimeoutMs: 20000,
    }),
    supabase: Object.freeze({
      url: 'https://slcpvmpsynkqdozvlsii.supabase.co',
      publishableKey: 'sb_publishable_jqJACnQHmCMcGjt0kG6Sug_ddknIbAA',
      restPath: '/rest/v1',
      storagePath: '/storage/v1',
    }),
    tables: Object.freeze({}),
    routes: Object.freeze([]),
  });

  window.NC = window.NC || { views: {}, state: {} };
})();
