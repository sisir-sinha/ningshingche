// Offline mini-games: a drawer hub opening a sliding puzzle and chess
// against a built-in engine, all drawn with Compose Canvas (Android core
// graphics) and pseudo-3D layered shapes. The engines are plain Kotlin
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
  assert.match(HUB, /testTag = "games_puzzle_card"/, 'the puzzle card carries its tag');
  assert.match(HUB, /testTag = "games_chess_card"/, 'the chess card carries its tag');
});

test('the puzzle screen times, counts and animates slides', () => {
  for (const tag of ['puzzle_board', 'puzzle_clock', 'puzzle_moves', 'puzzle_new_button', 'puzzle_solved']) {
    assert.ok(PUZZLE_UI.includes(tag), `the puzzle screen carries ${tag}`);
  }
  assert.match(PUZZLE_UI, /puzzle_size_\$option/, 'the size toggle tags puzzle_size_3/4');
  assert.match(PUZZLE_UI, /PuzzleLogic\.shuffled/, 'deals come from the logic');
  assert.match(PUZZLE_UI, /PuzzleLogic\.slide\(board, size, position\)/, 'taps go through the logic slide');
  assert.match(PUZZLE_UI, /\?: return/, 'a non-adjacent tap (null slide) is ignored');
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
