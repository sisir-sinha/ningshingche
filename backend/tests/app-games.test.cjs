// Offline mini-games: a drawer hub opening a sliding puzzle, chess
// against a built-in engine, and four more Canvas games, all with
// synthesized music/sound effects, per-user local scores, a signed-in
// gate and a name welcome. The engines are plain Kotlin
// with no Android types. Two engine bugs were caught by running them
// during development and are guarded here: legalMoves must test the
// MOVER's king after doMove flips the side to move (it once filtered out
// every checking move — perft(3) read 8890 instead of 8902), and the
// root search window must not use -Int.MIN_VALUE (it overflows and
// collapses the window, so bestMove only ever played its first move).
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const APP = path.join(__dirname, '..', '..', 'app', 'src', 'main', 'java', 'com', 'ningshingche', 'app');
const read = (rel) => fs.readFileSync(path.join(APP, rel), 'utf8');

const CHESS = read('games/ChessLogic.kt');
const PUZZLE = read('games/PuzzleLogic.kt');
const HUB = read('ui/screens/GamesScreen.kt');
const PUZZLE_UI = read('ui/screens/PuzzleGameScreen.kt');
const CHESS_UI = read('ui/screens/ChessGameScreen.kt');
const SCREEN = read('ui/navigation/Screen.kt');
const WORD = read('games/WordLogic.kt');
const MEMORY = read('games/MemoryLogic.kt');
const NUMBERS = read('games/NumberLogic.kt');
const QUIZ = read('games/ManipuriQuiz.kt');
const AUDIO = read('games/GameAudio.kt');
const SCORES = read('games/GameScoreStore.kt');
const MAIN_ACTIVITY = read('MainActivity.kt');
const CHROME = read('ui/screens/GameChrome.kt');
const QUIZ_CSV = fs.readFileSync(path.join(__dirname, '..', '..', 'app', 'src', 'main', 'assets', 'games', 'manipuri_quiz.csv'), 'utf8');
const WORD_CSV = fs.readFileSync(path.join(__dirname, '..', '..', 'app', 'src', 'main', 'assets', 'games', 'word_bank.csv'), 'utf8');
const RAW_DIR = path.join(__dirname, '..', '..', 'app', 'src', 'main', 'res', 'raw');
const WORD_UI = read('ui/screens/WordGameScreen.kt');
const MEMORY_UI = read('ui/screens/MemoryGameScreen.kt');
const NUMBERS_UI = read('ui/screens/NumberGameScreen.kt');
const QUIZ_UI = read('ui/screens/QuizGameScreen.kt');
const UPLOADER = read('data/remote/ImgBbUploader.kt');
const FORUM_SCREENS = read('ui/screens/ForumScreens.kt');
const PROFILE_UI = read('ui/screens/UserProfileScreen.kt');
const INVENTORY = fs.readFileSync(path.join(__dirname, '..', '..', 'i18n', 'strings_inventory.csv'), 'utf8');
const HOST = read('ui/reader/ReaderNavHost.kt');
const DRAWER = read('ui/components/PortalDrawer.kt');

test('both engines are plain Kotlin with no Android types', () => {
  assert.doesNotMatch(CHESS, /import android/, 'chess engine has no Android imports');
  assert.doesNotMatch(PUZZLE, /import android/, 'puzzle logic has no Android imports');
  assert.match(CHESS, /class ChessEngine/, 'the chess engine exists');
  assert.match(PUZZLE, /object PuzzleLogic/, 'the puzzle logic exists');
});

test('the chess engine plays the full rules and searches', () => {
  assert.match(CHESS, /fun legalMoves\(\)/, 'legal move generation');
  assert.match(CHESS, /CASTLE_WK/, 'castling rights');
  assert.match(CHESS, /epSquare/, 'en passant square');
  assert.match(CHESS, /promotion/, 'promotion handling');
  assert.match(CHESS, /fun isCheckmate\(\)/, 'checkmate detection');
  assert.match(CHESS, /fun isStalemate\(\)/, 'stalemate detection');
  assert.match(CHESS, /PST_PAWN/, 'piece-square tables');
  assert.match(CHESS, /fun bestMove\(depth: Int\)/, 'the alpha-beta opponent');
  assert.match(CHESS, /private fun search\(/, 'negamax search');
});

test('move filtering tests the mover’s king, not the enemy’s', () => {
  // Regression guard: after doMove the side to move has flipped, so the
  // king to test is the mover’s (!whiteToMove). Testing whiteToMove there
  // rejected every checking move (Qa4+, Bb5+, Qh5+ all vanished).
  assert.match(CHESS, /val moverWhite = !whiteToMove/, 'the mover is derived after the flip');
  assert.match(CHESS, /kingSquare\(moverWhite\)/, 'the mover’s king is the one tested');
  assert.doesNotMatch(CHESS, /kingSquare\(whiteToMove\)\n\s*val safe/, 'the flipped side is not tested');
});

test('the root search window never negates Int.MIN_VALUE', () => {
  assert.doesNotMatch(CHESS, /Int\.MIN_VALUE/, 'no overflowing window bound');
  assert.match(CHESS, /const val INF/, 'an explicit finite infinity');
  assert.match(CHESS, /search\(depth - 1, -INF, -alpha\)/, 'the root window');
});

test('the puzzle shuffles by legal slides, so every deal is solvable', () => {
  assert.match(PUZZLE, /fun shuffled\(/, 'the shuffle');
  assert.match(PUZZLE, /slideTargets\(board, size\)/, 'the walk only slides adjacent tiles');
  assert.match(PUZZLE, /fun slide\(/, 'the slide operation');
  assert.match(PUZZLE, /fun isSolved\(/, 'the solved check');
});

test('the hub offers both games from live Canvas previews', () => {
  assert.match(HUB, /games_hub/, 'the hub tag');
  assert.match(HUB, /games_puzzle_card/, 'the puzzle card');
  assert.match(HUB, /games_chess_card/, 'the chess card');
  assert.match(HUB, /Canvas\(/, 'the previews are drawn, not images');
  assert.match(HUB, /onOpenPuzzle/, 'the puzzle callback');
  assert.match(HUB, /onOpenChess/, 'the chess callback');
  assert.match(HUB, /"games_puzzle_card"/, 'the puzzle card carries its tag');
  assert.match(HUB, /"games_chess_card"/, 'the chess card carries its tag');
});

test('the puzzle screen times, counts and animates slides', () => {
  for (const tag of ['puzzle_board', 'puzzle_clock', 'puzzle_moves', 'puzzle_new_button', 'puzzle_solved']) {
    assert.ok(PUZZLE_UI.includes(tag), `the puzzle screen carries ${tag}`);
  }
  assert.match(PUZZLE_UI, /puzzle_size_\$option/, 'the size toggle tags puzzle_size_3/4');
  assert.match(PUZZLE_UI, /PuzzleLogic\.shuffled/, 'deals come from the logic');
  assert.match(PUZZLE_UI, /PuzzleLogic\.slide\(board, size, position\)/, 'taps go through the logic slide');
  assert.match(PUZZLE_UI, /next == null/, 'a non-adjacent tap (null slide) is caught');
  assert.match(PUZZLE_UI, /play\(context, "wrong"\)/, 'a non-adjacent tap plays the error sound');
  assert.match(PUZZLE_UI, /Canvas\(/, 'the board is one Canvas');
});

test('the chess screen plays White against the engine on a thread', () => {
  for (const tag of ['chess_board', 'chess_status', 'chess_new_button', 'chess_flip_button', 'chess_captured_by_player', 'chess_captured_by_engine']) {
    assert.ok(CHESS_UI.includes(tag), `the chess screen carries ${tag}`);
  }
  assert.match(CHESS_UI, /chess_depth_\$option/, 'the depth toggle tags chess_depth_1/2/3');
  assert.match(CHESS_UI, /Dispatchers\.Default/, 'the search runs off the UI thread');
  assert.match(CHESS_UI, /engine\.bestMove\(depth\)/, 'the reply comes from the engine');
  assert.match(CHESS_UI, /Canvas\(/, 'the board is one Canvas');
});

test('the games redraw on state change only — no frame loop', () => {
  for (const [name, src] of [['hub', HUB], ['puzzle', PUZZLE_UI], ['chess', CHESS_UI]]) {
    assert.doesNotMatch(src, /rememberInfiniteTransition/, `${name} has no infinite animation`);
    assert.doesNotMatch(src, /withFrameNanos|Choreographer/, `${name} drives no frame clock`);
  }
});

test('the drawer and the nav host reach all three screens', () => {
  assert.match(SCREEN, /Games : Screen\("games"\)/, 'the hub route');
  assert.match(SCREEN, /PuzzleGame : Screen\("games\/puzzle"\)/, 'the puzzle route');
  assert.match(SCREEN, /ChessGame : Screen\("games\/chess"\)/, 'the chess route');
  assert.match(HOST, /const val Games = "games"/, 'the hub destination name');
  assert.match(HOST, /composable\(ReaderRoute\.Games,/, 'the hub is a destination');
  assert.match(HOST, /GamesScreen\(/, 'the hub screen is hosted');
  assert.match(HOST, /onOpenPuzzle =/, 'the hub puzzle callback is wired by its real name');
  assert.match(HOST, /onOpenChess =/, 'the hub chess callback is wired by its real name');
  assert.match(HOST, /PuzzleGameScreen\(/, 'the puzzle screen is hosted');
  assert.match(HOST, /ChessGameScreen\(/, 'the chess screen is hosted');
  assert.match(DRAWER, /tNow\("খেলা"\)/, 'the drawer row label');
  assert.match(DRAWER, /Screen\.Games\.route/, 'the drawer row navigates to the hub');
});

test('the word, memory, number and quiz engines are plain Kotlin too', () => {
  for (const [name, src] of [['word', WORD], ['memory', MEMORY], ['numbers', NUMBERS], ['quiz', QUIZ]]) {
    assert.doesNotMatch(src, /import android/, `${name} logic has no Android imports`);
  }
  assert.match(WORD, /fun clustersOf\(/, 'bengali grapheme-cluster splitting');
  assert.match(WORD, /WordEntry\(1, "পাহাড়"/, 'the fallback mini-bank keeps the classic opener');
  assert.match(WORD, /fun parseCsv\(/, 'the word CSV parser');
  assert.match(WORD, /fun nextWord\(/, 'the no-repeat word deal');
  assert.match(WORD, /fun shuffledClusters\(/, 'the tile shuffle');
  assert.match(MEMORY, /fun newDeck\(/, 'the memory deck');
  assert.match(NUMBERS, /fun newGrid\(/, 'the number grid');
  assert.match(QUIZ, /fun shuffledOptions\(/, 'the quiz option shuffle');
  assert.match(QUIZ, /QUESTIONS_PER_GAME = 10/, 'ten questions per game');
  assert.match(QUIZ, /fun parseCsv\(/, 'the CSV bank parser');
  assert.match(QUIZ, /fun deal\(/, 'the no-repeat deal');
  assert.match(QUIZ, /seenIds - poolIds/, 'exhausting a pool resets only its own seen questions, so the next game cycles without immediate repeats');
});

test('the word and quiz banks are content, not interface copy', () => {
  // Like the magazine's own content data, the banks stay out of the
  // language templates; only the screens' chrome is translated.
  assert.match(INVENTORY, /^পাহাড়,,content/m, 'bank words classify as content');
  assert.doesNotMatch(fs.readFileSync(path.join(__dirname, '..', 'assets', 'lang', 'bn.csv'), 'utf8'), /পাহাড়/, 'bank words stay out of the templates');
});

test('the hub is a page that loads four games at a time', () => {
  assert.match(HUB, /GAMES_PAGE_SIZE = 4/, 'the page size');
  assert.match(HUB, /LazyVerticalGrid\(/, 'the paged grid');
  assert.match(HUB, /snapshotFlow/, 'scrolling to the end asks for more (layoutInfo observed in an effect, never in composition)');
  assert.doesNotMatch(HUB, /derivedStateOf \{[^}]*layoutInfo/, 'layoutInfo is not read during composition');
  assert.match(HUB, /loadedCount/, 'pages accumulate');
  assert.match(HUB, /games_load_more/, 'the load-more footer');
  for (const tag of ['games_word_card', 'games_memory_card', 'games_numbers_card', 'games_quiz_card']) {
    assert.ok(HUB.includes(tag), `the hub carries ${tag}`);
  }
  for (const cb of ['onOpenWord', 'onOpenMemory', 'onOpenNumbers', 'onOpenQuiz']) {
    assert.ok(HUB.includes(cb), `the hub exposes ${cb}`);
  }
});

test('শব্দজট deals shuffled clusters and checks the spelling', () => {
  for (const tag of ['word_board', 'word_tiles', 'word_hint', 'word_status', 'word_score', 'word_new_button']) {
    assert.ok(WORD_UI.includes(tag), `the word screen carries ${tag}`);
  }
  assert.match(WORD_UI, /word_level_\$option/, 'the level toggle');
  assert.match(WORD_UI, /WordLogic\.shuffledClusters/, 'tiles come from the logic');
  assert.match(WORD_UI, /WordLogic\.isCorrect/, 'the spelling is checked by the logic');
});

test('স্মৃতি জোড়া flips, keeps pairs and counts moves', () => {
  for (const tag of ['memory_board', 'memory_clock', 'memory_moves', 'memory_pairs', 'memory_status', 'memory_new_button']) {
    assert.ok(MEMORY_UI.includes(tag), `the memory screen carries ${tag}`);
  }
  assert.match(MEMORY_UI, /MemoryLogic\.newDeck/, 'the deck comes from the logic');
  assert.match(MEMORY_UI, /pendingClear/, 'a mismatch flips back after a beat');
});

test('সংখ্যা খোঁজ asks for ascending taps against the clock', () => {
  for (const tag of ['numbers_board', 'numbers_clock', 'numbers_target', 'numbers_mistakes', 'numbers_status', 'numbers_new_button']) {
    assert.ok(NUMBERS_UI.includes(tag), `the number screen carries ${tag}`);
  }
  assert.match(NUMBERS_UI, /NumberLogic\.newGrid/, 'the grid comes from the logic');
});

test('মণিপুরী কুইজ shuffles options and scores the run', () => {
  for (const tag of ['quiz_question', 'quiz_options', 'quiz_next_button', 'quiz_restart_button', 'quiz_progress', 'quiz_score', 'quiz_result']) {
    assert.ok(QUIZ_UI.includes(tag), `the quiz screen carries ${tag}`);
  }
  assert.match(QUIZ_UI, /quiz_option_\$optionIndex/, 'the option rows');
  assert.match(QUIZ_UI, /ManipuriQuiz\.shuffledOptions/, 'options are dealt by the logic');
  assert.match(QUIZ_UI, /ManipuriQuiz\.deal\(/, 'the run is dealt without repeats');
  assert.match(QUIZ_UI, /games\/manipuri_quiz\.csv/, 'the bank loads from the shipped CSV');
  assert.match(QUIZ_UI, /saveSeenQuizIds/, 'seen questions persist per user');
});

test('the Manipuri quiz bank holds 200+ valid questions', () => {
  const lines = QUIZ_CSV.trim().split('\n');
  assert.equal(lines[0], 'id,category,question,option1,option2,option3,option4,answer_index,source,difficulty', 'the CSV header');
  const rows = lines.slice(1).map((l) => l.split(','));
  assert.ok(rows.length >= 200, `at least 200 questions (got ${rows.length})`);
  const questions = new Set();
  const allowedCategories = new Set(['সমাজ ও সংস্কৃতি', 'ইতিহাস', 'পর্যালোচনা', 'রকমারি', 'সংস্কৃতি', 'বিজ্ঞান ও প্রযুক্তি']);
  for (const r of rows) {
    assert.equal(r.length, 10, 'every row has ten fields (nine plus difficulty)');
    assert.match(r[7], /^[0-3]$/, 'the answer index is 0..3');
    assert.equal(new Set(r.slice(3, 7)).size, 4, 'four distinct options');
    assert.ok(!questions.has(r[2]), 'questions are unique');
    questions.add(r[2]);
    assert.ok(allowedCategories.has(r[1]), `the bank only draws on the six owner-named categories (got ${r[1]})`);
    assert.doesNotMatch(r[2], /লেখক কে|রচয়িতা কে|কোন বিভাগে পড়ে|কোন ক্যাটাগরি/, 'no author/category meta questions');
  }
  assert.doesNotMatch(QUIZ_UI, /বাংলা কুইজ/, 'the old Bengali quiz title is gone');
  assert.match(QUIZ_UI, /মণিপুরী কুইজ/, 'the Manipuri quiz title');
  assert.match(HUB, /মণিপুরী কুইজ/, 'the hub card renamed');
  assert.doesNotMatch(HUB, /বাংলা কুইজ/, 'no Bengali quiz on the hub');
  assert.ok(!fs.existsSync(path.join(APP, 'games', 'QuizLogic.kt')), 'the old quiz engine is removed');
});

test('games carry synthesized music and sound effects', () => {
  assert.match(AUDIO, /SoundPool/, 'effects ride a SoundPool');
  assert.match(AUDIO, /MediaPlayer/, 'the music bed is a MediaPlayer');
  assert.match(AUDIO, /isLooping = true/, 'the music loops');
  assert.match(AUDIO, /R\.raw\.game_music/, 'the loop ships in res/raw');
  for (const name of ['tap', 'select', 'flip', 'move', 'capture', 'check', 'correct', 'wrong', 'intro', 'complete', 'lose']) {
    assert.ok(AUDIO.includes(`"${name}"`), `the ${name} effect is wired`);
  }
  for (const f of ['game_tap.wav', 'game_select.wav', 'game_flip.wav', 'game_move.wav', 'game_capture.wav', 'game_check.wav', 'game_correct.wav', 'game_wrong.wav', 'game_intro.wav', 'game_complete.wav', 'game_lose.wav', 'game_music.wav']) {
    assert.ok(fs.existsSync(path.join(RAW_DIR, f)), `${f} exists`);
    assert.ok(fs.statSync(path.join(RAW_DIR, f)).size > 1000, `${f} is non-trivial`);
  }
  for (const [name, src] of [['word', WORD_UI], ['memory', MEMORY_UI], ['numbers', NUMBERS_UI], ['puzzle', PUZZLE_UI], ['chess', CHESS_UI], ['quiz', QUIZ_UI]]) {
    assert.match(src, /GameAudio\.play\(/, `the ${name} screen plays sounds`);
  }
  assert.match(CHROME, /GameAudio\.startMusic/, 'entering a game starts the music');
  assert.match(CHROME, /\"intro\"/, 'entering a game plays the intro');
});

test('scores stay on the device, keyed by the signed-in user', () => {
  assert.match(SCORES, /getSharedPreferences/, 'the scoreboard is local storage');
  assert.doesNotMatch(SCORES, /supabase|http/i, 'no score ever leaves the device');
  assert.match(SCORES, /u_\$\{safe\(userId\)\}/, 'keys carry the user id');
  assert.match(CHROME, /rememberGameScore/, 'screens record through the shared helper');
  for (const [name, src] of [['word', WORD_UI], ['memory', MEMORY_UI], ['numbers', NUMBERS_UI], ['puzzle', PUZZLE_UI], ['chess', CHESS_UI], ['quiz', QUIZ_UI]]) {
    assert.match(src, /recordScore\(/, `the ${name} screen records its score`);
  }
});

test('each game welcomes the player by name', () => {
  assert.match(CHROME, /স্বাগতম, \{1\}!/, 'the welcome names the player');
  assert.match(CHROME, /games_score_chip/, 'the saved best rides the top bar');
  assert.match(CHROME, /games_music_toggle/, 'the music toggle');
  assert.match(CHROME, /games_sound_toggle/, 'the sound toggle');
  assert.match(CHROME, /top = 32\.dp/, 'the back button, game name and sound controls sit 32dp from the top');
  for (const [name, src] of [['word', WORD_UI], ['memory', MEMORY_UI], ['numbers', NUMBERS_UI], ['puzzle', PUZZLE_UI], ['chess', CHESS_UI], ['quiz', QUIZ_UI]]) {
    assert.match(src, /userName: String/, `the ${name} screen takes the player name`);
    assert.match(src, /GameTopBar\(/, `the ${name} screen wears the welcome bar`);
  }
  assert.match(HOST, /currentUser\?\.fullName/, 'the host hands over the account name');
  assert.match(HUB, /স্বাগতম, \{1\}!/, 'the hub welcomes too');
});

test('only signed-in users may play; guests see the login gate', () => {
  assert.match(CHROME, /fun GameLoginGate\(/, 'the gate component exists');
  assert.match(CHROME, /games_login_gate/, 'the gate is tagged');
  const gates = HOST.match(/GameLoginGate\(/g) || [];
  assert.equal(gates.length, 7, 'hub and six games are all gated');
  assert.match(HOST, /if \(isSignedIn\) \{[^}]*GamesScreen\(/, 'the hub opens only when signed in');
});

test('game screens hide the fixed bottom menu bar', () => {
  assert.match(HOST, /gameRoutes\.none \{ it == currentRoute \}/, 'bottom bar hidden on game routes');
  for (const r of ['ReaderRoute\.Games', 'ReaderRoute\.PuzzleGame', 'ReaderRoute\.ChessGame', 'ReaderRoute\.WordGame', 'ReaderRoute\.MemoryGame', 'ReaderRoute\.NumberGame', 'ReaderRoute\.QuizGame']) {
    assert.match(HOST, new RegExp(r), `${r} hides the bar`);
  }
});

test('the chess board reads as framed, beveled 3D-type 2D', () => {
  assert.match(CHESS_UI, /framePad/, 'the board sits in a frame');
  assert.match(CHESS_UI, /0xFF6B4A2F/, 'the wooden frame');
  assert.match(CHESS_UI, /drawOval\(/, 'contact shadows under pieces');
  assert.match(CHESS_UI, /Rim light/, 'gloss rim light on pieces');
});

test('the four new games have routes, destinations and drawer reach', () => {
  for (const route of ['games/word', 'games/memory', 'games/numbers', 'games/quiz']) {
    assert.ok(SCREEN.includes(`"${route}"`), `Screen carries ${route}`);
    assert.ok(HOST.includes(`"${route}"`), `ReaderRoute carries ${route}`);
  }
  for (const screen of ['WordGameScreen(', 'MemoryGameScreen(', 'NumberGameScreen(', 'QuizGameScreen(']) {
    assert.ok(HOST.includes(screen), `the host destinations ${screen}`);
  }
  assert.match(HOST, /onOpenWord =/, 'the hub word callback is wired by its real name');
  assert.match(HOST, /onOpenMemory =/, 'the hub memory callback is wired by its real name');
  assert.match(HOST, /onOpenNumbers =/, 'the hub numbers callback is wired by its real name');
  assert.match(HOST, /onOpenQuiz =/, 'the hub quiz callback is wired by its real name');
});

test('hsl palettes stay inside the 0..1 range Color requires', () => {
  // Regression guard: percent-style saturation/lightness (55f) pushed
  // the RGB components outside [0,1] and Color threw during the games
  // page's first draw — the crash on tapping Game in the drawer.
  for (const [name, src] of [['hub', HUB], ['puzzle', PUZZLE_UI], ['numbers', NUMBERS_UI]]) {
    for (const m of src.matchAll(/Color\.hsl\(([^)]*)\)/g)) {
      const args = m[1].split(',').slice(1).join(',');
      for (const lit of args.matchAll(/(\d+(?:\.\d+)?)f/g)) {
        assert.ok(parseFloat(lit[1]) <= 1, `${name}: Color.hsl(${m[1]}) leaves the 0..1 range`);
      }
    }
  }
});

test('every game shows its play score on its own window and stores it locally', () => {
  // Each playing screen carries a live score chip (word_score / quiz_score
  // always did; puzzle/memory/numbers/chess join them), and the finished
  // score still lands in the on-device GameScoreStore.
  for (const [tag, src] of [
    ['puzzle_score', PUZZLE_UI],
    ['memory_score', MEMORY_UI],
    ['numbers_score', NUMBERS_UI],
    ['chess_score', CHESS_UI],
  ]) {
    assert.ok(src.includes(`"${tag}"`), `${tag} chip is on its game window`);
  }
  for (const src of [PUZZLE_UI, MEMORY_UI, NUMBERS_UI, CHESS_UI]) {
    assert.match(src, /liveScore/, 'the chip shows the score the run is earning right now');
    assert.match(src, /recordScore\(/, 'the finished score is still recorded locally');
  }
  assert.match(CHROME, /fun rememberGameBestScore/, 'the stored best is read locally for the card');
  assert.match(SCORES, /nsc_game_scores/, 'scores stay in the on-device store');
});

test('a wrong move or wrong key press plays the error sound', () => {
  // Puzzle illegal tile, chess illegal destination/selection, word
  // occupied tile / full slots / empty slot, memory face-up tap — every
  // rejected interaction now buzzes instead of staying silent.
  for (const [name, src] of [
    ['puzzle', PUZZLE_UI],
    ['chess', CHESS_UI],
    ['word', WORD_UI],
    ['memory', MEMORY_UI],
  ]) {
    assert.match(src, /play\(context, "wrong"\)/, `${name} plays the error sound on a wrong move`);
  }
});

test('each game plays its own background music', () => {
  for (const key of ['game_music_word', 'game_music_puzzle', 'game_music_chess', 'game_music_memory', 'game_music_numbers', 'game_music_quiz']) {
    assert.ok(fs.existsSync(path.join(RAW_DIR, key + '.wav')), `${key}.wav exists`);
    assert.match(AUDIO, new RegExp(`R\\.raw\\.${key}`), `${key} is wired into GameAudio`);
  }
  assert.match(AUDIO, /fun startMusic\(context: Context, game: String\?/, 'startMusic takes the game key');
  assert.match(CHROME, /GameAudio\.startMusic\(context, gameKey\)/, 'the top bar starts the track of the game on screen');
});

test('finishing a game shows a full-screen score card modal', () => {
  assert.match(CHROME, /fun GameCompletionModal/, 'the shared completion modal exists');
  assert.match(CHROME, /usePlatformDefaultWidth = false/, 'the modal covers the full screen');
  assert.match(CHROME, /testTag\("games_completion_score"\)/, 'the card carries the score just earned');
  assert.match(CHROME, /testTag\("games_completion_modal"\)/, 'the card itself is tagged');
  assert.match(CHROME, /List\(170\)/, 'the congratulation confetti pieces are bigger and denser');
  for (const [name, src] of [
    ['puzzle', PUZZLE_UI],
    ['chess', CHESS_UI],
    ['memory', MEMORY_UI],
    ['numbers', NUMBERS_UI],
    ['quiz', QUIZ_UI],
  ]) {
    assert.match(src, /GameCompletionModal\(/, `${name} congratulates with the score-card modal`);
  }
});

test('the games hub cards are thumbnail and name only, no subtitle', () => {
  assert.doesNotMatch(HUB, /val subtitle/, 'no subtitle field remains on the hub cards');
  assert.doesNotMatch(HUB, /game\.subtitle/, 'no subtitle line is rendered under the thumbnails');
});

test('the word bank CSV holds 200+ words dealt without repeats', () => {
  const lines = WORD_CSV.trim().split('\n');
  assert.equal(lines[0], 'id,word,hint,category,level', 'the shipped header');
  const rows = lines.slice(1).map((l) => l.split(','));
  assert.ok(rows.length >= 200, `at least 200 words (got ${rows.length})`);
  const counts = { 1: 0, 2: 0, 3: 0 };
  const words = new Set();
  const ids = new Set();
  for (const r of rows) {
    assert.equal(r.length, 5, 'five fields per row');
    assert.ok(r[1] && r[2] && r[3], 'word, hint and category are present');
    assert.ok(!words.has(r[1]), `no duplicate word: ${r[1]}`);
    words.add(r[1]);
    assert.ok(!ids.has(r[0]), `ids are unique: ${r[0]}`);
    ids.add(r[0]);
    counts[r[4]] = (counts[r[4]] || 0) + 1;
  }
  for (const lv of [1, 2, 3]) {
    assert.ok(counts[String(lv)] >= 60, `level ${lv} carries ${counts[String(lv)]} words`);
  }
  assert.match(WORD, /seenIds \+ pick\.id/, 'a dealt word joins the seen set');
  assert.match(WORD_UI, /games\/word_bank\.csv/, 'the word screen loads the shipped bank');
  assert.match(WORD_UI, /word_seen_/, 'dealt words are remembered per user and level');
  assert.match(WORD_UI, /WordLogic\.nextWord/, 'the screen deals through the no-repeat rule');
});

test('the Manipuri quiz deals easy, medium and hard tiers', () => {
  const lines = QUIZ_CSV.trim().split('\n');
  const rows = lines.slice(1).map((l) => l.split(','));
  const counts = { 1: 0, 2: 0, 3: 0 };
  for (const r of rows) {
    assert.equal(r.length, 10, 'ten fields including difficulty');
    assert.ok(['1', '2', '3'].includes(r[9]), `difficulty is a tier on question ${r[0]}`);
    counts[r[9]] = (counts[r[9]] || 0) + 1;
  }
  for (const lv of [1, 2, 3]) {
    assert.ok(counts[String(lv)] >= 40, `tier ${lv} carries ${counts[String(lv)]} questions`);
  }
  assert.match(QUIZ, /DIFF_EASY = 1/, 'the tier constants');
  assert.match(QUIZ, /difficulty in 1\.\.3/, 'dealing can filter to a single tier');
  assert.match(QUIZ_UI, /quiz_level_\$option/, 'the tier chips sit on the quiz screen');
  assert.match(QUIZ_UI, /ManipuriQuiz\.DIFF_MEDIUM/, 'the quiz opens on the medium tier');
});

test('game music pauses while the app is not active and resumes on return', () => {
  assert.match(AUDIO, /fun pauseMusic\(\)/, 'the music bed can be paused');
  assert.match(AUDIO, /musicPaused = true/, 'a background pause is remembered, not just a stop');
  assert.match(AUDIO, /fun resumeMusic\(\)/, 'the bed resumes when the app returns');
  assert.match(MAIN_ACTIVITY, /GameAudio\.pauseMusic\(\)/, 'leaving the foreground pauses the game music');
  assert.match(MAIN_ACTIVITY, /GameAudio\.resumeMusic\(\)/, 'returning to the foreground resumes it');
});

test('the chess board spans the full width and takes the spare height', () => {
  assert.match(CHESS_UI, /BoxWithConstraints/, 'the board area is measured before sizing');
  assert.match(CHESS_UI, /\.weight\(1f\)/, 'the board area takes the height the chrome leaves behind');
  assert.match(CHESS_UI, /minOf\(maxWidth, maxHeight\)/, 'the square board fits the smaller side whole');
  assert.doesNotMatch(CHESS_UI, /padding\(horizontal = 16\.dp, vertical = 12\.dp\)/, 'no screen-edge inset keeps the board from the edges');
});

test('no user-visible text names the image host', () => {
  // The host's name (and any talk of API keys) must never reach the
  // screen: upload errors, the forum cover hint and the profile photo
  // label all speak plainly about "the photo" instead.
  assert.doesNotMatch(UPLOADER, /ImgBB আপলোড|ImgBB ত্রুটি|ImgBB API Key|ইমেজবিবি/, 'uploader errors stay brand-free');
  assert.doesNotMatch(FORUM_SCREENS, /ছবি ImgBB/, 'the forum cover hint stays brand-free');
  assert.doesNotMatch(PROFILE_UI, /প্রোফাইল ছবি \(ImgBB\)/, 'the profile photo label stays brand-free');
  assert.match(UPLOADER, /ছবি আপলোড ব্যর্থ হয়েছে/, 'upload failures still explain themselves');
});
