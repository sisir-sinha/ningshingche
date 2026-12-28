package com.ningshingche.app.games

/**
 * A complete little chess engine in plain Kotlin: full legal move
 * generation (castling, en passant, promotion), check/checkmate/stalemate
 * detection, and a negamax alpha-beta opponent with material +
 * piece-square evaluation. No Android types anywhere, so the rules can be
 * read (and tested) without a device, and the search runs off the UI
 * thread in well under a frame budget at the depths the game offers.
 *
 * Board indexing: square 0 is a8, 63 is h1 — row 0 is the eighth rank,
 * file 0 is the a-file. White pieces are positive, black negative:
 * pawn 1, knight 2, bishop 3, rook 4, queen 5, king 6.
 */
data class ChessMove(val from: Int, val to: Int, val promotion: Int = ChessEngine.QUEEN)

class ChessEngine {

    companion object {
        const val EMPTY = 0
        const val PAWN = 1
        const val KNIGHT = 2
        const val BISHOP = 3
        const val ROOK = 4
        const val QUEEN = 5
        const val KING = 6

        const val CASTLE_WK = 1
        const val CASTLE_WQ = 2
        const val CASTLE_BK = 4
        const val CASTLE_BQ = 8

        private const val MATE = 1_000_000
        private const val INF = 1_000_000_000
        private val VALUES = intArrayOf(0, 100, 320, 330, 500, 975, 20000)

        // Piece-square tables from White's side, eighth rank first.
        private val PST_PAWN = intArrayOf(
            0, 0, 0, 0, 0, 0, 0, 0,
            50, 50, 50, 50, 50, 50, 50, 50,
            10, 10, 20, 30, 30, 20, 10, 10,
            5, 5, 10, 25, 25, 10, 5, 5,
            0, 0, 0, 20, 20, 0, 0, 0,
            5, -5, -10, 0, 0, -10, -5, 5,
            5, 10, 10, -20, -20, 10, 10, 5,
            0, 0, 0, 0, 0, 0, 0, 0
        )
        private val PST_KNIGHT = intArrayOf(
            -50, -40, -30, -30, -30, -30, -40, -50,
            -40, -20, 0, 0, 0, 0, -20, -40,
            -30, 0, 10, 15, 15, 10, 0, -30,
            -30, 5, 15, 20, 20, 15, 5, -30,
            -30, 0, 15, 20, 20, 15, 0, -30,
            -30, 5, 10, 15, 15, 10, 5, -30,
            -40, -20, 0, 5, 5, 0, -20, -40,
            -50, -40, -30, -30, -30, -30, -40, -50
        )
        private val PST_BISHOP = intArrayOf(
            -20, -10, -10, -10, -10, -10, -10, -20,
            -10, 0, 0, 0, 0, 0, 0, -10,
            -10, 0, 5, 10, 10, 5, 0, -10,
            -10, 5, 5, 10, 10, 5, 5, -10,
            -10, 0, 10, 10, 10, 10, 0, -10,
            -10, 10, 10, 10, 10, 10, 10, -10,
            -10, 5, 0, 0, 0, 0, 5, -10,
            -20, -10, -10, -10, -10, -10, -10, -20
        )
        private val PST_ROOK = intArrayOf(
            0, 0, 0, 0, 0, 0, 0, 0,
            5, 10, 10, 10, 10, 10, 10, 5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            0, 0, 0, 5, 5, 0, 0, 0
        )
        private val PST_QUEEN = intArrayOf(
            -20, -10, -10, -5, -5, -10, -10, -20,
            -10, 0, 0, 0, 0, 0, 0, -10,
            -10, 0, 5, 5, 5, 5, 0, -10,
            -5, 0, 5, 5, 5, 5, 0, -5,
            0, 0, 5, 5, 5, 5, 0, -5,
            -10, 5, 5, 5, 5, 5, 0, -10,
            -10, 0, 5, 0, 0, 0, 0, -10,
            -20, -10, -10, -5, -5, -10, -10, -20
        )
        private val PST_KING = intArrayOf(
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -20, -30, -30, -40, -40, -30, -30, -20,
            -10, -20, -20, -20, -20, -20, -20, -10,
            20, 20, 0, 0, 0, 0, 20, 20,
            20, 30, 10, 0, 0, 10, 30, 20
        )
        private val PSTS = arrayOf(PST_PAWN, PST_KNIGHT, PST_BISHOP, PST_ROOK, PST_QUEEN, PST_KING)

        private val KNIGHT_STEPS = arrayOf(
            intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, -2), intArrayOf(-1, 2),
            intArrayOf(1, -2), intArrayOf(1, 2), intArrayOf(2, -1), intArrayOf(2, 1)
        )
        private val KING_STEPS = arrayOf(
            intArrayOf(-1, -1), intArrayOf(-1, 0), intArrayOf(-1, 1), intArrayOf(0, -1),
            intArrayOf(0, 1), intArrayOf(1, -1), intArrayOf(1, 0), intArrayOf(1, 1)
        )
        private val DIAGONALS = arrayOf(
            intArrayOf(-1, -1), intArrayOf(-1, 1), intArrayOf(1, -1), intArrayOf(1, 1)
        )
        private val STRAIGHTS = arrayOf(
            intArrayOf(-1, 0), intArrayOf(1, 0), intArrayOf(0, -1), intArrayOf(0, 1)
        )
    }

    val board = IntArray(64)
    var whiteToMove = true
        private set
    private var castling = CASTLE_WK or CASTLE_WQ or CASTLE_BK or CASTLE_BQ
    private var epSquare = -1

    private class Undo(
        val captured: Int,
        val castling: Int,
        val epSquare: Int,
        val epicaptureSquare: Int,
        val promotion: Boolean
    )

    init {
        reset()
    }

    fun reset() {
        board.fill(EMPTY)
        val back = intArrayOf(ROOK, KNIGHT, BISHOP, QUEEN, KING, BISHOP, KNIGHT, ROOK)
        for (f in 0..7) {
            board[f] = -back[f]
            board[8 + f] = -PAWN
            board[48 + f] = PAWN
            board[56 + f] = back[f]
        }
        whiteToMove = true
        castling = CASTLE_WK or CASTLE_WQ or CASTLE_BK or CASTLE_BQ
        epSquare = -1
    }

    fun pieceAt(square: Int): Int = board[square]

    fun kingSquare(white: Boolean): Int {
        val king = if (white) KING else -KING
        for (i in 0..63) if (board[i] == king) return i
        return -1
    }

    fun inCheck(white: Boolean): Boolean {
        val king = kingSquare(white)
        return king >= 0 && isAttacked(king, byWhite = !white)
    }

    fun isAttacked(square: Int, byWhite: Boolean): Boolean {
        val r = square / 8
        val f = square % 8
        val sign = if (byWhite) 1 else -1
        // Pawns: a white pawn attacks upward (row-1), so it sits one row below the target.
        val pawnRow = if (byWhite) r + 1 else r - 1
        if (pawnRow in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val pf = f + df
                if (pf in 0..7 && board[pawnRow * 8 + pf] == sign * PAWN) return true
            }
        }
        for (step in KNIGHT_STEPS) {
            val nr = r + step[0]
            val nf = f + step[1]
            if (nr in 0..7 && nf in 0..7 && board[nr * 8 + nf] == sign * KNIGHT) return true
        }
        for (step in KING_STEPS) {
            val nr = r + step[0]
            val nf = f + step[1]
            if (nr in 0..7 && nf in 0..7 && board[nr * 8 + nf] == sign * KING) return true
        }
        for (dir in DIAGONALS) {
            var nr = r + dir[0]
            var nf = f + dir[1]
            while (nr in 0..7 && nf in 0..7) {
                val p = board[nr * 8 + nf]
                if (p != EMPTY) {
                    if (p == sign * BISHOP || p == sign * QUEEN) return true
                    break
                }
                nr += dir[0]
                nf += dir[1]
            }
        }
        for (dir in STRAIGHTS) {
            var nr = r + dir[0]
            var nf = f + dir[1]
            while (nr in 0..7 && nf in 0..7) {
                val p = board[nr * 8 + nf]
                if (p != EMPTY) {
                    if (p == sign * ROOK || p == sign * QUEEN) return true
                    break
                }
                nr += dir[0]
                nf += dir[1]
            }
        }
        return false
    }

    fun legalMoves(): List<ChessMove> {
        val pseudo = pseudoMoves()
        val legal = ArrayList<ChessMove>(pseudo.size)
        for (move in pseudo) {
            val undo = doMove(move)
            // doMove flipped the side to move, so the mover is !whiteToMove:
            // the move stands only if the mover's own king is safe.
            val moverWhite = !whiteToMove
            val king = kingSquare(moverWhite)
            val safe = king < 0 || !isAttacked(king, byWhite = !moverWhite)
            undoMove(move, undo)
            if (safe) legal.add(move)
        }
        return legal
    }

    fun isCheckmate(): Boolean = inCheck(whiteToMove) && legalMoves().isEmpty()

    fun isStalemate(): Boolean = !inCheck(whiteToMove) && legalMoves().isEmpty()

    /** Plays a move for good (the UI's path; search uses do/undo directly). */
    fun make(move: ChessMove) {
        doMove(move)
    }

    private fun pseudoMoves(): List<ChessMove> {
        val moves = ArrayList<ChessMove>(48)
        val white = whiteToMove
        for (sq in 0..63) {
            val piece = board[sq]
            if (piece == EMPTY || (piece > 0) != white) continue
            val r = sq / 8
            val f = sq % 8
            when (kotlin.math.abs(piece)) {
                PAWN -> pawnMoves(sq, r, f, white, moves)
                KNIGHT -> stepMoves(sq, r, f, white, KNIGHT_STEPS, moves)
                KING -> {
                    stepMoves(sq, r, f, white, KING_STEPS, moves)
                    castleMoves(sq, white, moves)
                }
                BISHOP -> slideMoves(sq, r, f, white, DIAGONALS, moves)
                ROOK -> slideMoves(sq, r, f, white, STRAIGHTS, moves)
                QUEEN -> {
                    slideMoves(sq, r, f, white, DIAGONALS, moves)
                    slideMoves(sq, r, f, white, STRAIGHTS, moves)
                }
            }
        }
        return moves
    }

    private fun pawnMoves(sq: Int, r: Int, f: Int, white: Boolean, moves: MutableList<ChessMove>) {
        val dir = if (white) -1 else 1
        val startRow = if (white) 6 else 1
        val lastRow = if (white) 0 else 7
        val oneRow = r + dir
        if (oneRow in 0..7 && board[oneRow * 8 + f] == EMPTY) {
            moves.add(ChessMove(sq, oneRow * 8 + f, if (oneRow == lastRow) QUEEN else PAWN))
            val twoRow = r + 2 * dir
            if (r == startRow && board[twoRow * 8 + f] == EMPTY) {
                moves.add(ChessMove(sq, twoRow * 8 + f))
            }
        }
        for (df in intArrayOf(-1, 1)) {
            val nf = f + df
            if (nf !in 0..7 || oneRow !in 0..7) continue
            val target = oneRow * 8 + nf
            val victim = board[target]
            if (victim != EMPTY && (victim > 0) != white) {
                moves.add(ChessMove(sq, target, if (oneRow == lastRow) QUEEN else PAWN))
            } else if (target == epSquare) {
                moves.add(ChessMove(sq, target))
            }
        }
    }

    private fun stepMoves(
        sq: Int, r: Int, f: Int, white: Boolean,
        steps: Array<IntArray>, moves: MutableList<ChessMove>
    ) {
        for (step in steps) {
            val nr = r + step[0]
            val nf = f + step[1]
            if (nr !in 0..7 || nf !in 0..7) continue
            val victim = board[nr * 8 + nf]
            if (victim == EMPTY || (victim > 0) != white) {
                moves.add(ChessMove(sq, nr * 8 + nf))
            }
        }
    }

    private fun slideMoves(
        sq: Int, r: Int, f: Int, white: Boolean,
        dirs: Array<IntArray>, moves: MutableList<ChessMove>
    ) {
        for (dir in dirs) {
            var nr = r + dir[0]
            var nf = f + dir[1]
            while (nr in 0..7 && nf in 0..7) {
                val target = nr * 8 + nf
                val victim = board[target]
                if (victim == EMPTY) {
                    moves.add(ChessMove(sq, target))
                } else {
                    if ((victim > 0) != white) moves.add(ChessMove(sq, target))
                    break
                }
                nr += dir[0]
                nf += dir[1]
            }
        }
    }

    private fun castleMoves(sq: Int, white: Boolean, moves: MutableList<ChessMove>) {
        val enemyWhite = !white
        if (white && sq == 60) {
            if ((castling and CASTLE_WK) != 0 && board[61] == EMPTY && board[62] == EMPTY &&
                board[63] == ROOK && !isAttacked(60, enemyWhite) && !isAttacked(61, enemyWhite) && !isAttacked(62, enemyWhite)
            ) moves.add(ChessMove(60, 62))
            if ((castling and CASTLE_WQ) != 0 && board[59] == EMPTY && board[58] == EMPTY && board[57] == EMPTY &&
                board[56] == ROOK && !isAttacked(60, enemyWhite) && !isAttacked(59, enemyWhite) && !isAttacked(58, enemyWhite)
            ) moves.add(ChessMove(60, 58))
        }
        if (!white && sq == 4) {
            if ((castling and CASTLE_BK) != 0 && board[5] == EMPTY && board[6] == EMPTY &&
                board[7] == -ROOK && !isAttacked(4, enemyWhite) && !isAttacked(5, enemyWhite) && !isAttacked(6, enemyWhite)
            ) moves.add(ChessMove(4, 6))
            if ((castling and CASTLE_BQ) != 0 && board[3] == EMPTY && board[2] == EMPTY && board[1] == EMPTY &&
                board[0] == -ROOK && !isAttacked(4, enemyWhite) && !isAttacked(3, enemyWhite) && !isAttacked(2, enemyWhite)
            ) moves.add(ChessMove(4, 2))
        }
    }

    private fun doMove(move: ChessMove): Undo {
        val piece = board[move.from]
        val white = piece > 0
        val type = kotlin.math.abs(piece)
        var captured = board[move.to]
        var epicaptureSquare = -1
        if (type == PAWN && move.to == epSquare && captured == EMPTY && move.from % 8 != move.to % 8) {
            epicaptureSquare = move.to + if (white) 8 else -8
            captured = board[epicaptureSquare]
            board[epicaptureSquare] = EMPTY
        }
        val promotion = type == PAWN && (move.to / 8 == 0 || move.to / 8 == 7)
        val undo = Undo(captured, castling, epSquare, epicaptureSquare, promotion)
        board[move.to] = if (type == PAWN && (move.to / 8 == 0 || move.to / 8 == 7)) {
            if (white) QUEEN else -QUEEN
        } else {
            piece
        }
        board[move.from] = EMPTY
        // Castling rook swing.
        if (type == KING && kotlin.math.abs(move.to - move.from) == 2) {
            when (move.to) {
                62 -> { board[61] = board[63]; board[63] = EMPTY }
                58 -> { board[59] = board[56]; board[56] = EMPTY }
                6 -> { board[5] = board[7]; board[7] = EMPTY }
                2 -> { board[3] = board[0]; board[0] = EMPTY }
            }
        }
        // Castling rights.
        if (type == KING) {
            castling = if (white) castling and (CASTLE_BK or CASTLE_BQ) else castling and (CASTLE_WK or CASTLE_WQ)
        }
        if (move.from == 63 || move.to == 63) castling = castling and CASTLE_WK.inv()
        if (move.from == 56 || move.to == 56) castling = castling and CASTLE_WQ.inv()
        if (move.from == 7 || move.to == 7) castling = castling and CASTLE_BK.inv()
        if (move.from == 0 || move.to == 0) castling = castling and CASTLE_BQ.inv()
        // En-passant target for the next move only.
        epSquare = if (type == PAWN && kotlin.math.abs(move.to - move.from) == 16) {
            (move.from + move.to) / 2
        } else {
            -1
        }
        whiteToMove = !whiteToMove
        return undo
    }

    private fun undoMove(move: ChessMove, undo: Undo) {
        whiteToMove = !whiteToMove
        val moved = board[move.to]
        val type = kotlin.math.abs(moved)
        board[move.from] = if (undo.promotion) (if (whiteToMove) PAWN else -PAWN) else moved
        board[move.to] = EMPTY
        if (undo.epicaptureSquare >= 0) {
            board[undo.epicaptureSquare] = undo.captured
        } else {
            board[move.to] = undo.captured
        }
        if (type == KING && kotlin.math.abs(move.to - move.from) == 2) {
            when (move.to) {
                62 -> { board[63] = board[61]; board[61] = EMPTY }
                58 -> { board[56] = board[59]; board[59] = EMPTY }
                6 -> { board[7] = board[5]; board[5] = EMPTY }
                2 -> { board[0] = board[3]; board[3] = EMPTY }
            }
        }
        castling = undo.castling
        epSquare = undo.epSquare
    }

    /** Material + placement, from White's point of view. */
    private fun evaluate(): Int {
        var score = 0
        for (sq in 0..63) {
            val piece = board[sq]
            if (piece == EMPTY) continue
            val type = kotlin.math.abs(piece)
            val table = PSTS[type - 1]
            val pst = if (piece > 0) table[sq] else table[(7 - sq / 8) * 8 + sq % 8]
            score += (VALUES[type] + pst) * (if (piece > 0) 1 else -1)
        }
        return score
    }

    private fun ordered(moves: List<ChessMove>): List<ChessMove> =
        moves.sortedByDescending { move ->
            val victim = kotlin.math.abs(board[move.to])
            if (victim == EMPTY) 0 else VALUES[victim] * 10 - VALUES[kotlin.math.abs(board[move.from])] / 10
        }

    private fun search(depth: Int, alpha: Int, beta: Int): Int {
        if (depth == 0) {
            return (if (whiteToMove) 1 else -1) * evaluate()
        }
        val moves = legalMoves()
        if (moves.isEmpty()) {
            return if (inCheck(whiteToMove)) -MATE - depth else 0
        }
        var best = -INF
        var currentAlpha = alpha
        for (move in ordered(moves)) {
            val undo = doMove(move)
            val score = -search(depth - 1, -beta, -currentAlpha)
            undoMove(move, undo)
            if (score > best) best = score
            if (best > currentAlpha) currentAlpha = best
            if (currentAlpha >= beta) break
        }
        return best
    }

    /** The engine's pick for the side to move, at the given search depth. */
    fun bestMove(depth: Int): ChessMove? {
        val moves = legalMoves()
        if (moves.isEmpty()) return null
        var bestMove: ChessMove? = null
        var best = -INF
        var alpha = -INF
        for (move in ordered(moves)) {
            val undo = doMove(move)
            val score = -search(depth - 1, -INF, -alpha)
            undoMove(move, undo)
            if (score > best) {
                best = score
                bestMove = move
            }
            if (score > alpha) alpha = score
        }
        return bestMove
    }
}
