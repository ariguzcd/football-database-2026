import java.io.*;
import java.sql.*;
import java.util.*;

/**
 * COMP 3380 - Football Database Interface
 * Premier League & La Liga (Transfermarkt)
 *
 * Compile: javac -cp .:mssql-jdbc-11.2.0.jre11.jar FootballDB.java
 * Run:     java  -cp .:mssql-jdbc-11.2.0.jre11.jar FootballDB
 */
public class FootballDB {

    private static Connection conn;
    private static Scanner scanner = new Scanner(System.in);

    // ── Connection ─────────────────────────────────────────────────────────────
    public static void main(String[] args) {

        Properties prop = new Properties();
        try (FileInputStream f = new FileInputStream("auth.cfg")) {
            prop.load(f);
        } catch (IOException e) {
            System.out.println("ERROR: Could not read auth.cfg — " + e.getMessage());
            System.exit(1);
        }

        String user     = prop.getProperty("username");
        String password = prop.getProperty("password");
        String group    = prop.getProperty("group", "01");

        if (user == null || password == null) {
            System.out.println("ERROR: username or password missing in auth.cfg");
            System.exit(1);
        }

        String url = "jdbc:sqlserver://uranium.cs.umanitoba.ca:1433;"
                   + "database=cs3380" + group + ";"
                   + "user=" + user + ";"
                   + "password=" + password + ";"
                   + "encrypt=false;"
                   + "trustServerCertificate=true;"
                   + "loginTimeout=30;";

        System.out.println("Connecting to database cs3380" + group + "...");
        try {
            conn = DriverManager.getConnection(url);
            System.out.println("Connected successfully.\n");
        } catch (SQLException e) {
            System.out.println("ERROR: Could not connect — " + e.getMessage());
            System.exit(1);
        }

        mainMenu();

        try { conn.close(); } catch (SQLException ignored) {}
        System.out.println("Goodbye!");
    }

    // ── Main Menu ──────────────────────────────────────────────────────────────
    private static void mainMenu() {
        while (true) {
            System.out.println("╔══════════════════════════════════════════════════╗");
            System.out.println("║     COMP 3380 - Football Database Interface      ║");
            System.out.println("║         Premier League & La Liga                 ║");
            System.out.println("╠══════════════════════════════════════════════════╣");
            System.out.println("║  PLAYER QUERIES                                  ║");
            System.out.println("║   1.  Top scorers in a season                    ║");
            System.out.println("║   2.  Player career stats                        ║");
            System.out.println("║   3.  Players with most assists in a season      ║");
            System.out.println("║   4.  Market value history for a player          ║");
            System.out.println("║   5.  Players with most yellow/red cards         ║");
            System.out.println("║  CLUB QUERIES                                    ║");
            System.out.println("║   6.  Club season summary (W/D/L, goals)         ║");
            System.out.println("║   7.  Top clubs by total goals scored            ║");
            System.out.println("║   8.  Most expensive transfers by club           ║");
            System.out.println("║  MATCH QUERIES                                   ║");
            System.out.println("║   9.  Highest scoring games                      ║");
            System.out.println("║   10. Head-to-head record between two clubs      ║");
            System.out.println("║   11. Games with most red cards                  ║");
            System.out.println("║  ADVANCED QUERIES                                ║");
            System.out.println("║   12. Players who transferred between PL & LaLiga║");
            System.out.println("║   13. Top scorer per club in a season            ║");
            System.out.println("║   14. League comparison: avg goals per game      ║");
            System.out.println("║   15. Player with peak market value over career  ║");
            System.out.println("║  DATABASE MANAGEMENT                             ║");
            System.out.println("║   16. Browse clubs                               ║");
            System.out.println("║   17. Browse players by club                     ║");
            System.out.println("║   18. Delete all data                            ║");
            System.out.println("║   0.  Exit                                       ║");
            System.out.println("╚══════════════════════════════════════════════════╝");
            System.out.print("Choose an option: ");

            String input = scanner.nextLine().trim();

            switch (input) {
                case "1":  topScorers();              break;
                case "2":  playerCareerStats();       break;
                case "3":  topAssists();              break;
                case "4":  marketValueHistory();      break;
                case "5":  mostCards();               break;
                case "6":  clubSeasonSummary();       break;
                case "7":  topClubsByGoals();         break;
                case "8":  topTransfersByClub();      break;
                case "9":  highestScoringGames();     break;
                case "10": headToHead();              break;
                case "11": mostRedCards();            break;
                case "12": crossLeagueTransfers();    break;
                case "13": topScorerPerClub();        break;
                case "14": leagueGoalComparison();    break;
                case "15": peakMarketValue();         break;
                case "16": browseClubs();             break;
                case "17": browsePlayersByClub();     break;
                case "18": deleteAllData();           break;
                case "0":  return;
                default:   System.out.println("Invalid option. Please try again.\n");
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // HELPER UTILITIES
    // ══════════════════════════════════════════════════════════════════════════

    /** Print a result set as a formatted table. */
    private static void printResults(ResultSet rs) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        int cols = meta.getColumnCount();
        int[] widths = new int[cols];
        String[] headers = new String[cols];

        for (int i = 0; i < cols; i++) {
            headers[i] = meta.getColumnLabel(i + 1);
            widths[i] = headers[i].length();
        }

        // Buffer rows so we can compute column widths
        List<String[]> rows = new ArrayList<>();
        while (rs.next()) {
            String[] row = new String[cols];
            for (int i = 0; i < cols; i++) {
                String val = rs.getString(i + 1);
                row[i] = val == null ? "NULL" : val;
                widths[i] = Math.max(widths[i], row[i].length());
            }
            rows.add(row);
        }

        if (rows.isEmpty()) {
            System.out.println("  (no results)\n");
            return;
        }

        // Print header
        printSeparator(widths);
        printRow(headers, widths);
        printSeparator(widths);
        for (String[] row : rows) {
            printRow(row, widths);
        }
        printSeparator(widths);
        System.out.println("  " + rows.size() + " row(s)\n");
    }

    private static void printRow(String[] row, int[] widths) {
        StringBuilder sb = new StringBuilder("| ");
        for (int i = 0; i < row.length; i++) {
            sb.append(String.format("%-" + widths[i] + "s", row[i]));
            sb.append(i < row.length - 1 ? " | " : " |");
        }
        System.out.println(sb);
    }

    private static void printSeparator(int[] widths) {
        StringBuilder sb = new StringBuilder("+");
        for (int w : widths) {
            sb.append("-".repeat(w + 2)).append("+");
        }
        System.out.println(sb);
    }

    /** Prompt for a non-empty string input. */
    private static String promptString(String label) {
        while (true) {
            System.out.print(label + ": ");
            String val = scanner.nextLine().trim();
            if (!val.isEmpty()) return val;
            System.out.println("  Input cannot be empty.");
        }
    }

    /** Prompt for an integer input, returns -1 if blank (optional). */
    private static int promptInt(String label) {
        while (true) {
            System.out.print(label + ": ");
            String val = scanner.nextLine().trim();
            try {
                return Integer.parseInt(val);
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a valid integer.");
            }
        }
    }

    /** Prompt for N (limit) for top-N queries */
    private static int promptN() {
        while (true) {
            System.out.print("How many results to show (e.g. 10): ");
            String val = scanner.nextLine().trim();
            try {
                int n = Integer.parseInt(val);
                if (n > 0 && n <= 100) return n;
                System.out.println("  Please enter a number between 1 and 100.");
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a valid number.");
            }
        }
    }

    private static void pause() {
        System.out.print("Press Enter to continue...");
        scanner.nextLine();
        System.out.println();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 1 — Top scorers in a season
    // ══════════════════════════════════════════════════════════════════════════
    private static void topScorers() {
        System.out.println("\n── Top Scorers in a Season ──");
        System.out.println("Available leagues: Premier League (GB1) | La Liga (ES1)");
        String comp   = promptString("Competition ID (GB1 or ES1)").toUpperCase();
        int    season = promptInt("Season year (e.g. 2023)");
        int    n      = promptN();

        // Validate comp to prevent injection (whitelist)
        if (!comp.equals("GB1") && !comp.equals("ES1")) {
            System.out.println("  Invalid competition ID. Must be GB1 or ES1.\n");
            pause(); return;
        }

        String sql =
            "SELECT TOP (?) p.name AS Player, c.name AS Club, " +
            "       SUM(a.goals) AS Goals, SUM(a.assists) AS Assists, " +
            "       SUM(a.minutes_played) AS Minutes " +
            "FROM appearances a " +
            "JOIN players p  ON a.player_id    = p.player_id " +
            "JOIN clubs   c  ON a.player_club_id = c.club_id " +
            "JOIN games   g  ON a.game_id       = g.game_id " +
            "WHERE g.competition_id = ? AND g.season = ? " +
            "GROUP BY p.name, c.name " +
            "ORDER BY Goals DESC, Assists DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, n);
            ps.setString(2, comp);
            ps.setInt(3, season);
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 2 — Player career stats
    // ══════════════════════════════════════════════════════════════════════════
    private static void playerCareerStats() {
        System.out.println("\n── Player Career Stats ──");
        String name = promptString("Player name (or partial)");

        String sql =
            "SELECT p.name AS Player, c.name AS [Current Club], " +
            "       p.position AS Position, p.country_of_citizenship AS Nationality, " +
            "       COUNT(DISTINCT a.game_id)   AS Appearances, " +
            "       SUM(a.goals)                AS Goals, " +
            "       SUM(a.assists)              AS Assists, " +
            "       SUM(a.yellow_cards)         AS [Yellow Cards], " +
            "       SUM(a.red_cards)            AS [Red Cards], " +
            "       SUM(a.minutes_played)       AS [Total Minutes] " +
            "FROM players p " +
            "LEFT JOIN clubs       c ON p.current_club_id = c.club_id " +
            "LEFT JOIN appearances a ON p.player_id       = a.player_id " +
            "WHERE p.name LIKE ? " +
            "GROUP BY p.name, c.name, p.position, p.country_of_citizenship " +
            "ORDER BY Goals DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + name + "%");
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 3 — Top assisters in a season
    // ══════════════════════════════════════════════════════════════════════════
    private static void topAssists() {
        System.out.println("\n── Top Assists in a Season ──");
        System.out.println("Available leagues: Premier League (GB1) | La Liga (ES1)");
        String comp   = promptString("Competition ID (GB1 or ES1)").toUpperCase();
        int    season = promptInt("Season year (e.g. 2023)");
        int    n      = promptN();

        if (!comp.equals("GB1") && !comp.equals("ES1")) {
            System.out.println("  Invalid competition ID.\n"); pause(); return;
        }

        String sql =
            "SELECT TOP (?) p.name AS Player, c.name AS Club, " +
            "       SUM(a.assists) AS Assists, SUM(a.goals) AS Goals " +
            "FROM appearances a " +
            "JOIN players p ON a.player_id     = p.player_id " +
            "JOIN clubs   c ON a.player_club_id = c.club_id " +
            "JOIN games   g ON a.game_id        = g.game_id " +
            "WHERE g.competition_id = ? AND g.season = ? " +
            "GROUP BY p.name, c.name " +
            "ORDER BY Assists DESC, Goals DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, n);
            ps.setString(2, comp);
            ps.setInt(3, season);
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 4 — Market value history for a player
    // ══════════════════════════════════════════════════════════════════════════
    private static void marketValueHistory() {
        System.out.println("\n── Market Value History ──");
        String name = promptString("Player name (or partial)");

        String sql =
            "SELECT p.name AS Player, pv.date AS Date, " +
            "       pv.market_value_in_eur AS [Market Value (EUR)], " +
            "       c.name AS Club " +
            "FROM player_valuations pv " +
            "JOIN players p ON pv.player_id      = p.player_id " +
            "LEFT JOIN clubs c ON pv.current_club_id = c.club_id " +
            "WHERE p.name LIKE ? " +
            "ORDER BY p.name, pv.date DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + name + "%");
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 5 — Most disciplinary cards
    // ══════════════════════════════════════════════════════════════════════════
    private static void mostCards() {
        System.out.println("\n── Most Disciplinary Cards ──");
        System.out.println("Card type: 1 = Yellow  2 = Red  3 = Both");
        String choice = promptString("Choice (1/2/3)");
        int n = promptN();

        String cardCol;
        String cardLabel;
        if (choice.equals("2")) {
            cardCol = "SUM(a.red_cards)";
            cardLabel = "Red Cards";
        } else if (choice.equals("3")) {
            cardCol = "SUM(a.yellow_cards) + SUM(a.red_cards)";
            cardLabel = "Total Cards";
        } else {
            cardCol = "SUM(a.yellow_cards)";
            cardLabel = "Yellow Cards";
        }

        String sql =
            "SELECT TOP (?) p.name AS Player, c.name AS Club, " +
            "       SUM(a.yellow_cards) AS [Yellow Cards], " +
            "       SUM(a.red_cards)    AS [Red Cards], " +
            "       (" + cardCol + ") AS [Sort Column] " +
            "FROM appearances a " +
            "JOIN players p ON a.player_id      = p.player_id " +
            "JOIN clubs   c ON a.player_club_id  = c.club_id " +
            "GROUP BY p.name, c.name " +
            "ORDER BY [Sort Column] DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, n);
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 6 — Club season summary
    // ══════════════════════════════════════════════════════════════════════════
    private static void clubSeasonSummary() {
        System.out.println("\n── Club Season Summary ──");
        System.out.println("Available leagues: Premier League (GB1) | La Liga (ES1)");
        String comp   = promptString("Competition ID (GB1 or ES1)").toUpperCase();
        int    season = promptInt("Season year (e.g. 2023)");

        if (!comp.equals("GB1") && !comp.equals("ES1")) {
            System.out.println("  Invalid competition ID.\n"); pause(); return;
        }

        String sql =
            "SELECT c.name AS Club, " +
            "       COUNT(cg.game_id)                          AS Played, " +
            "       SUM(CASE WHEN cg.is_win  = 1  THEN 1 ELSE 0 END) AS Wins, " +
            "       SUM(CASE WHEN cg.is_win  = 0  THEN 1 ELSE 0 END) AS Draws, " +
            "       SUM(CASE WHEN cg.is_win  = -1 THEN 1 ELSE 0 END) AS Losses, " +
            "       SUM(cg.goals)           AS [Goals For], " +
            "       SUM(cg.goals_conceded)  AS [Goals Against], " +
            "       SUM(cg.goals) - SUM(cg.goals_conceded) AS GD, " +
            "       SUM(CASE WHEN cg.is_win=1 THEN 3 WHEN cg.is_win=0 THEN 1 ELSE 0 END) AS Points " +
            "FROM club_games cg " +
            "JOIN clubs c ON cg.club_id = c.club_id " +
            "JOIN games g ON cg.game_id = g.game_id " +
            "WHERE g.competition_id = ? AND g.season = ? " +
            "GROUP BY c.name " +
            "ORDER BY Points DESC, GD DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, comp);
            ps.setInt(2, season);
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 7 — Top clubs by total goals scored
    // ══════════════════════════════════════════════════════════════════════════
    private static void topClubsByGoals() {
        System.out.println("\n── Top Clubs by Total Goals Scored ──");
        int n = promptN();

        String sql =
            "SELECT TOP (?) c.name AS Club, co.name AS League, " +
            "       SUM(cg.goals) AS [Total Goals], " +
            "       COUNT(DISTINCT cg.game_id) AS Games, " +
            "       CAST(SUM(cg.goals) * 1.0 / COUNT(DISTINCT cg.game_id) AS DECIMAL(4,2)) AS [Goals/Game] " +
            "FROM club_games cg " +
            "JOIN clubs        c  ON cg.club_id         = c.club_id " +
            "JOIN competitions co ON c.domestic_competition_id = co.competition_id " +
            "GROUP BY c.name, co.name " +
            "ORDER BY [Total Goals] DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, n);
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 8 — Most expensive transfers by club
    // ══════════════════════════════════════════════════════════════════════════
    private static void topTransfersByClub() {
        System.out.println("\n── Most Expensive Transfers Involving a Club ──");
        String clubName = promptString("Club name (or partial)");
        int n = promptN();

        String sql =
            "SELECT TOP (?) p.name AS Player, " +
            "       t.from_club_name AS [From], t.to_club_name AS [To], " +
            "       t.transfer_date  AS Date, " +
            "       t.transfer_fee   AS [Fee (EUR)], " +
            "       t.market_value_in_eur AS [Market Value] " +
            "FROM transfers t " +
            "JOIN players p ON t.player_id = p.player_id " +
            "WHERE t.from_club_name LIKE ? OR t.to_club_name LIKE ? " +
            "ORDER BY t.transfer_fee DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, n);
            ps.setString(2, "%" + clubName + "%");
            ps.setString(3, "%" + clubName + "%");
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 9 — Highest scoring games
    // ══════════════════════════════════════════════════════════════════════════
    private static void highestScoringGames() {
        System.out.println("\n── Highest Scoring Games ──");
        int n = promptN();

        String sql =
            "SELECT TOP (?) " +
            "       hc.name AS [Home Club], g.home_club_goals AS [H Goals], " +
            "       g.away_club_goals  AS [A Goals], ac.name AS [Away Club], " +
            "       (g.home_club_goals + g.away_club_goals) AS [Total Goals], " +
            "       g.date AS Date, co.name AS League " +
            "FROM games g " +
            "JOIN clubs        hc ON g.home_club_id   = hc.club_id " +
            "JOIN clubs        ac ON g.away_club_id   = ac.club_id " +
            "JOIN competitions co ON g.competition_id = co.competition_id " +
            "ORDER BY [Total Goals] DESC, g.date DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, n);
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 10 — Head-to-head between two clubs
    // ══════════════════════════════════════════════════════════════════════════
    private static void headToHead() {
        System.out.println("\n── Head-to-Head Record ──");
        String club1 = promptString("First club name (or partial)");
        String club2 = promptString("Second club name (or partial)");

        String sql =
            "SELECT g.date AS Date, co.name AS League, g.season AS Season, " +
            "       hc.name AS [Home], g.home_club_goals AS HG, " +
            "       g.away_club_goals AS AG, ac.name AS [Away] " +
            "FROM games g " +
            "JOIN clubs        hc ON g.home_club_id   = hc.club_id " +
            "JOIN clubs        ac ON g.away_club_id   = ac.club_id " +
            "JOIN competitions co ON g.competition_id = co.competition_id " +
            "WHERE (hc.name LIKE ? AND ac.name LIKE ?) " +
            "   OR (hc.name LIKE ? AND ac.name LIKE ?) " +
            "ORDER BY g.date DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + club1 + "%");
            ps.setString(2, "%" + club2 + "%");
            ps.setString(3, "%" + club2 + "%");
            ps.setString(4, "%" + club1 + "%");
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 11 — Games with most red cards
    // ══════════════════════════════════════════════════════════════════════════
    private static void mostRedCards() {
        System.out.println("\n── Games with Most Red Cards ──");
        int n = promptN();

        String sql =
            "SELECT TOP (?) " +
            "       hc.name AS [Home], ac.name AS [Away], g.date AS Date, " +
            "       SUM(a.red_cards) AS [Red Cards], " +
            "       SUM(a.yellow_cards) AS [Yellow Cards], " +
            "       co.name AS League " +
            "FROM appearances a " +
            "JOIN games        g  ON a.game_id        = g.game_id " +
            "JOIN clubs        hc ON g.home_club_id   = hc.club_id " +
            "JOIN clubs        ac ON g.away_club_id   = ac.club_id " +
            "JOIN competitions co ON g.competition_id = co.competition_id " +
            "GROUP BY hc.name, ac.name, g.date, co.name, g.game_id " +
            "ORDER BY [Red Cards] DESC, [Yellow Cards] DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, n);
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 12 — Players who transferred between PL and La Liga
    // ══════════════════════════════════════════════════════════════════════════
    private static void crossLeagueTransfers() {
        System.out.println("\n── Players Who Transferred Between Premier League & La Liga ──");
        int n = promptN();

        String sql =
            "SELECT TOP (?) p.name AS Player, " +
            "       t.from_club_name AS [From Club], t.to_club_name AS [To Club], " +
            "       t.transfer_date  AS Date, " +
            "       t.transfer_fee   AS [Fee (EUR)] " +
            "FROM transfers t " +
            "JOIN players p       ON t.player_id    = p.player_id " +
            "JOIN clubs   cfrom   ON t.from_club_id = cfrom.club_id " +
            "JOIN clubs   cto     ON t.to_club_id   = cto.club_id " +
            "WHERE (cfrom.domestic_competition_id = 'GB1' AND cto.domestic_competition_id = 'ES1') " +
            "   OR (cfrom.domestic_competition_id = 'ES1' AND cto.domestic_competition_id = 'GB1') " +
            "ORDER BY t.transfer_fee DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, n);
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 13 — Top scorer per club in a season
    // ══════════════════════════════════════════════════════════════════════════
    private static void topScorerPerClub() {
        System.out.println("\n── Top Scorer Per Club in a Season ──");
        System.out.println("Available leagues: Premier League (GB1) | La Liga (ES1)");
        String comp   = promptString("Competition ID (GB1 or ES1)").toUpperCase();
        int    season = promptInt("Season year (e.g. 2023)");

        if (!comp.equals("GB1") && !comp.equals("ES1")) {
            System.out.println("  Invalid competition ID.\n"); pause(); return;
        }

        String sql =
            "WITH ranked AS ( " +
            "  SELECT p.name AS Player, c.name AS Club, " +
            "         SUM(a.goals) AS Goals, " +
            "         RANK() OVER (PARTITION BY c.club_id ORDER BY SUM(a.goals) DESC) AS rnk " +
            "  FROM appearances a " +
            "  JOIN players p ON a.player_id      = p.player_id " +
            "  JOIN clubs   c ON a.player_club_id  = c.club_id " +
            "  JOIN games   g ON a.game_id         = g.game_id " +
            "  WHERE g.competition_id = ? AND g.season = ? " +
            "  GROUP BY p.name, c.name, c.club_id " +
            ") " +
            "SELECT Club, Player, Goals FROM ranked WHERE rnk = 1 ORDER BY Goals DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, comp);
            ps.setInt(2, season);
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 14 — League comparison: average goals per game by season
    // ══════════════════════════════════════════════════════════════════════════
    private static void leagueGoalComparison() {
        System.out.println("\n── League Comparison: Average Goals per Game by Season ──");

        String sql =
            "SELECT co.name AS League, g.season AS Season, " +
            "       COUNT(g.game_id) AS Games, " +
            "       SUM(g.home_club_goals + g.away_club_goals) AS [Total Goals], " +
            "       CAST(SUM(g.home_club_goals + g.away_club_goals) * 1.0 " +
            "            / COUNT(g.game_id) AS DECIMAL(4,2)) AS [Avg Goals/Game] " +
            "FROM games g " +
            "JOIN competitions co ON g.competition_id = co.competition_id " +
            "GROUP BY co.name, g.season " +
            "ORDER BY g.season DESC, co.name";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 15 — Player with peak market value over career
    // ══════════════════════════════════════════════════════════════════════════
    private static void peakMarketValue() {
        System.out.println("\n── Players by Peak Career Market Value ──");
        int n = promptN();

        String sql =
            "SELECT TOP (?) p.name AS Player, p.position AS Position, " +
            "       p.country_of_citizenship AS Nationality, " +
            "       MAX(pv.market_value_in_eur) AS [Peak Value (EUR)], " +
            "       MIN(pv.date) AS [First Valuation], " +
            "       MAX(pv.date) AS [Last Valuation] " +
            "FROM player_valuations pv " +
            "JOIN players p ON pv.player_id = p.player_id " +
            "GROUP BY p.name, p.position, p.country_of_citizenship " +
            "ORDER BY [Peak Value (EUR)] DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, n);
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 16 — Browse clubs
    // ══════════════════════════════════════════════════════════════════════════
    private static void browseClubs() {
        System.out.println("\n── Browse Clubs ──");
        System.out.println("Available leagues: Premier League (GB1) | La Liga (ES1) | All (leave blank)");
        System.out.print("Competition ID (or press Enter for all): ");
        String comp = scanner.nextLine().trim().toUpperCase();

        String sql;
        PreparedStatement ps;
        try {
            if (comp.equals("GB1") || comp.equals("ES1")) {
                sql = "SELECT c.club_id AS ID, c.name AS Club, co.name AS League, " +
                      "       c.squad_size AS [Squad Size], c.stadium_name AS Stadium, " +
                      "       c.coach_name AS Coach " +
                      "FROM clubs c " +
                      "JOIN competitions co ON c.domestic_competition_id = co.competition_id " +
                      "WHERE c.domestic_competition_id = ? " +
                      "ORDER BY c.name";
                ps = conn.prepareStatement(sql);
                ps.setString(1, comp);
            } else {
                sql = "SELECT c.club_id AS ID, c.name AS Club, co.name AS League, " +
                      "       c.squad_size AS [Squad Size], c.stadium_name AS Stadium, " +
                      "       c.coach_name AS Coach " +
                      "FROM clubs c " +
                      "JOIN competitions co ON c.domestic_competition_id = co.competition_id " +
                      "ORDER BY co.name, c.name";
                ps = conn.prepareStatement(sql);
            }
            System.out.println();
            printResults(ps.executeQuery());
            ps.close();
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 17 — Browse players by club
    // ══════════════════════════════════════════════════════════════════════════
    private static void browsePlayersByClub() {
        System.out.println("\n── Browse Players by Club ──");
        String clubName = promptString("Club name (or partial)");

        String sql =
            "SELECT p.player_id AS ID, p.name AS Player, p.position AS Position, " +
            "       p.foot AS Foot, p.height_in_cm AS [Height (cm)], " +
            "       p.country_of_citizenship AS Nationality, " +
            "       p.market_value_in_eur AS [Market Value (EUR)] " +
            "FROM players p " +
            "JOIN clubs c ON p.current_club_id = c.club_id " +
            "WHERE c.name LIKE ? " +
            "ORDER BY p.position, p.name";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + clubName + "%");
            System.out.println();
            printResults(ps.executeQuery());
        } catch (SQLException e) {
            System.out.println("Query error: " + e.getMessage() + "\n");
        }
        pause();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // QUERY 18 — Delete all data
    // ══════════════════════════════════════════════════════════════════════════
    private static void deleteAllData() {
        System.out.println("\n── Delete All Data ──");
        System.out.print("WARNING: This will delete ALL rows from all tables. Type YES to confirm: ");
        String confirm = scanner.nextLine().trim();
        if (!confirm.equals("YES")) {
            System.out.println("  Cancelled.\n");
            return;
        }

        String[] tables = {
            "transfers", "player_valuations", "game_events",
            "club_games", "appearances", "games",
            "players", "clubs", "competitions"
        };

        try {
            for (String t : tables) {
                // Using string concatenation here is safe because table names
                // are hardcoded above — not from user input.
                conn.createStatement().executeUpdate("DELETE FROM " + t);
                System.out.println("  Cleared " + t);
            }
            System.out.println("All data deleted.\n");
            System.out.println("To repopulate: run populate.py with your credentials.\n");
        } catch (SQLException e) {
            System.out.println("Error: " + e.getMessage() + "\n");
        }
        pause();
    }
}
