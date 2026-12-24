'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '../../app/src/main/java/com/ningshingche/app/ui');
const read = file => fs.readFileSync(path.join(root, file), 'utf8');
const bar = read('reader/ReaderBottomNavigation.kt');
const host = read('reader/ReaderNavHost.kt');

test('bottom navigation has four ordered destinations and defaults to home', () => {
  const tags = [...bar.matchAll(/testTag\("bottom_(menu|home|music|forum)"\)/g)].map(m => m[1]);
  assert.deepEqual(tags, ['menu', 'home', 'music', 'forum']);
  assert.match(bar, /ReaderRoute\.Home\s*->\s*ReaderBottomTab\.Home/);
  assert.doesNotMatch(bar, /ReaderBottomTab.Video|bottom_video/);
  assert.ok(read('components/PortalDrawer.kt').includes('Screen.Videos.route'));
  assert.match(bar, /ReaderRoute\.MusicGenre/);
  assert.match(bar, /ReaderRoute\.ForumThread/);
  assert.match(host, /onMenu\s*=\s*\{\s*coroutineScope\.launch\s*\{\s*drawerState\.open\(\)/);
  for (const route of ['Home', 'Music', 'Forum']) {
    assert.ok(host.includes(`requestBottomRoot(ReaderRoute.${route})`));
  }
});

test('top menu is removed and mini player respects the bottom bar', () => {
  for (const file of ['reader/HomeScreen.kt', 'screens/ExploreScreen.kt']) {
    const source = read(file);
    assert.doesNotMatch(source, /onMenuClick|hamburger_menu_button|ai_menu_button/);
  }
  assert.match(host, /currentRoute != ReaderRoute\.Splash/);
  assert.match(host, /currentRoute != ReaderRoute\.FirstRun/);
  assert.match(host, /!keyboardVisible/);
  assert.match(host, /aboveBottomNavigation\s*=\s*showBottomNavigation/);
  assert.match(host, /pendingNavigation/);
  assert.match(read('components/MusicPlayer.kt'), /if \(aboveBottomNavigation\) Modifier else Modifier\.navigationBarsPadding\(\)/);
});


test('bottom tabs clear nested routes and do not restore saved section stacks', () => {
  const routing = read('reader/BottomNavigationRouting.kt');
  assert.match(host, /fun requestBottomRoot\(route: String\) \{\s*requestNavigation \{ navController\.navigateToBottomRoot\(route\) \}/);
  assert.match(routing, /require\(route in setOf\(ReaderRoute\.Home, ReaderRoute\.Music, ReaderRoute\.Forum\)\)/);
  assert.match(routing, /getBackStackEntry\(ReaderRoute\.Home\)/);
  assert.match(routing, /popBackStack\(ReaderRoute\.Home, inclusive = false, saveState = false\)/);
  assert.match(routing, /popUpTo\(graph\.id\) \{ inclusive = false; saveState = false \}/);
  assert.match(routing, /if \(route != ReaderRoute\.Home\)[\s\S]*navigate\(route\)[\s\S]*restoreState = false/);
  assert.doesNotMatch(routing, /restoreState = true|saveState = true/);
  // Editor safety remains in the path for the bottom bar too.
  assert.match(host, /fun requestNavigation\(action: \(\) -> Unit\)[\s\S]*ReaderRoute\.NewArticle[\s\S]*pendingNavigation = action/);
});


test('dashboard uses its own tabs rather than stacking the app-wide bottom bar', () => {
  const visibility = read('reader/DashboardNavigationVisibility.kt');
  assert.match(visibility, /route == ReaderRoute\.UserDashboardPattern/);
  assert.match(visibility, /route == ReaderRoute\.UserDashboard/);
  assert.match(host, /dashboardHasBottomNavigation = isDashboardRoute\(currentRoute\)/);
  assert.match(host, /!dashboardHasBottomNavigation && !keyboardVisible/);
  assert.match(host, /if \(showBottomNavigation \|\| showMiniBar\) Modifier\.consumeWindowInsets/);
  assert.match(host, /showBottomNavigation \|\| dashboardHasBottomNavigation/);
  assert.match(read('screens/UserDashboardScreen.kt'), /bottomBar\s*=\s*\{\s*DashboardBottomBar\(/);
});
