// vc78: the bundled faces are Mekholi (default), Hind Siliguri and Noto Sans
// Bengali — chosen per reader in Settings — the Guide / Colour Palette /
// Notifications sections of Settings open collapsed, the account card's rows
// sit tighter, and the app logo is the new PNG (the old SVG is gone).
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const ROOT = path.join(__dirname, '..', '..');
const APP = path.join(ROOT, 'app', 'src', 'main', 'java', 'com', 'ningshingche', 'app');
const read = (rel) => fs.readFileSync(path.join(APP, rel), 'utf8');

const TYPE = read('ui/theme/Type.kt');
const MODELS = read('data/model/Models.kt');
const REPO = read('data/preferences/UserPreferencesRepository.kt');
const MAIN = read('MainActivity.kt');
const SETTINGS = read('ui/screens/SettingsScreen.kt');
const EDITOR = read('ui/components/HtmlContentEditor.kt');

test('three bundled faces, Mekholi the default', () => {
  for (const [family, res] of [
    ['MekholiFont', 'mekholi_regular'],
    ['HindSiliguriFont', 'hind_siliguri_regular'],
    ['NotoSansBengaliFont', 'noto_sans_bengali_regular'],
  ]) {
    assert.match(TYPE, new RegExp(`val ${family}: FontFamily = bundledFamily\\(R\\.font\\.${res}\\)`), family);
    assert.ok(fs.existsSync(path.join(ROOT, 'app', 'src', 'main', 'res', 'font', `${res}.ttf`)), `${res}.ttf ships`);
  }
  assert.match(TYPE, /LocalAppFont = staticCompositionLocalOf<FontFamily> \{ MekholiFont \}/, 'the local defaults to Mekholi');
  assert.match(TYPE, /fun AppFontChoice\.family\(\)/, 'choice resolves to a family');
  assert.match(MODELS, /enum class AppFontChoice \{\s*MEKHOLI, HIND_SILIGURI, NOTO_SANS_BENGALI\s*\}/);
  assert.match(MODELS, /val appFont: AppFontChoice = AppFontChoice\.MEKHOLI/, 'stored default is Mekholi');
  assert.match(REPO, /APP_FONT = stringPreferencesKey\("app_font"\)/);
  assert.match(REPO, /suspend fun updateAppFont\(choice: AppFontChoice\)/);
  assert.match(MAIN, /LocalAppFont provides preferences\.appFont\.family\(\)/, 'the root provides the pick');
});

test('no screen names the old face any more', () => {
  assert.ok(!/Kalpurush/.test(TYPE), 'Type.kt no longer defines it');
  assert.ok(!fs.existsSync(path.join(ROOT, 'app', 'src', 'main', 'res', 'font', 'kalpurush.ttf')), 'the TTF is gone');
  assert.match(EDITOR, /AppWebFont\.css\(viewContext, editorFontRes\)/, 'the WebView editor embeds the chosen face');
  assert.ok(!/openRawResource\(com\.ningshingche\.app\.R\.font\.kalpurush\)/.test(EDITOR), 'editor no longer reads the deleted font');
});

test('the font picker sits in Settings, each name in its own face', () => {
  assert.match(SETTINGS, /testTag\("settings_font_" \+ choice\.name\.lowercase\(\)\)/);
  assert.match(SETTINGS, /fontFamily = choice\.family\(\)/, 'the row label is set in the face it chooses');
  assert.match(SETTINGS, /viewModel\.updateAppFont\(choice\)/);
  assert.match(SETTINGS, /AppFontChoice\.MEKHOLI -> "Mekholi"/);
});

test('Guide, Palette and Notifications open collapsed', () => {
  assert.match(SETTINGS, /testTag\("settings_guide_header"\)/);
  assert.match(SETTINGS, /AnimatedVisibility\(visible = expanded\)/, 'guide body hidden until tapped');
  assert.match(SETTINGS, /var paletteExpanded by remember \{ mutableStateOf\(false\) \}/, 'palette starts shut');
  assert.match(SETTINGS, /testTag\("settings_palette_header"\)/);
  assert.match(SETTINGS, /AnimatedVisibility\(visible = paletteExpanded\)/);
  assert.match(SETTINGS, /var notifyExpanded by remember \{ mutableStateOf\(false\) \}/, 'notifications start shut');
  assert.match(SETTINGS, /testTag\("settings_notify_header"\)/);
  assert.match(SETTINGS, /AnimatedVisibility\(visible = notifyExpanded\)/);
});

test('the account card rows sit tighter', () => {
  assert.match(SETTINGS, /verticalArrangement = Arrangement\.spacedBy\(2\.dp\)\s*\) \{\s*val signedIn = currentUser/, 'rows no longer spread 12dp apart');
  assert.match(SETTINGS, /testTag\("settings_sign_out_button"\)/);
  assert.match(SETTINGS, /testTag\("settings_blocked_users"\)/);
  assert.match(SETTINGS, /testTag\("settings_delete_account_button"\)/);
});

test('the new logo replaced the SVG everywhere', () => {
  const res = path.join(ROOT, 'app', 'src', 'main', 'res');
  assert.ok(fs.existsSync(path.join(res, 'drawable-nodpi', 'ic_ningshingche_logo.png')), 'in-app logo is the PNG');
  assert.ok(fs.existsSync(path.join(res, 'drawable-nodpi', 'ic_launcher_foreground.png')), 'adaptive foreground is the PNG');
  assert.ok(!fs.existsSync(path.join(res, 'drawable', 'ic_ningshingche_logo.xml')), 'vector logo gone');
  assert.ok(!fs.existsSync(path.join(res, 'drawable', 'ic_launcher_foreground.xml')), 'vector foreground gone');
  assert.ok(!fs.existsSync(path.join(ROOT, 'backend', 'assets', 'images', 'Ningshingche-Logo.svg')), 'the SVG source is gone');
  const adaptive = fs.readFileSync(path.join(res, 'mipmap-anydpi-v26', 'ic_launcher.xml'), 'utf8');
  assert.match(adaptive, /@drawable\/ic_launcher_foreground/, 'adaptive icon points at the new foreground');
});

test('every NotificationKind has a title (the whens are exhaustive)', () => {
  // ANNOUNCEMENT joined the enum in vc75; the two title whens in
  // ContentNotice were never taught it, which the compiler (rightly)
  // refuses. Both now name it, so a future kind fails here first.
  const NOTICE = read('notifications/ContentNotice.kt');
  assert.match(NOTICE, /NotificationKind\.ANNOUNCEMENT -> tNow\("ঘোষণা"\)/, 'itemTitle covers ANNOUNCEMENT');
  assert.match(NOTICE, /NotificationKind\.ANNOUNCEMENT -> tNow\("\{1\}টি ঘোষণা", count\)/, 'summaryTitle covers ANNOUNCEMENT');
});

test('versionCode is 80', () => {
  const gradle = fs.readFileSync(path.join(ROOT, 'app', 'build.gradle.kts'), 'utf8');
  assert.match(gradle, /versionCode = 80/);
});
