import java.io.*;
import java.sql.*;
import java.util.*;

/**
 * COMP 3380 - Database Population Script
 * Streams CSVs line-by-line to avoid OutOfMemoryError on large files.
 *
 * Compile: javac -cp .;mssql-jdbc-11.2.0.jre11.jar PopulateDB.java
 * Run:     java  -cp .;mssql-jdbc-11.2.0.jre11.jar PopulateDB
 * Delete & repopulate: java -cp .;mssql-jdbc-11.2.0.jre11.jar PopulateDB --delete
 */
public class PopulateDB {

    private static Connection conn;
    private static final Set<String>  validCompIds   = new HashSet<>(Arrays.asList("GB1","ES1"));
    private static final Set<Integer> validClubIds   = new HashSet<>();
    private static final Set<Integer> validPlayerIds = new HashSet<>();
    private static final Set<Integer> validGameIds   = new HashSet<>();

    public static void main(String[] args) throws Exception {
        Properties prop = new Properties();
        try (FileInputStream f = new FileInputStream("auth.cfg")) { prop.load(f); }
        catch (IOException e) { System.out.println("ERROR: Cannot read auth.cfg"); System.exit(1); }

        String user     = prop.getProperty("username");
        String password = prop.getProperty("password");
        String group    = prop.getProperty("group","01");

        String url = "jdbc:sqlserver://uranium.cs.umanitoba.ca:1433;"
                   + "database=cs3380" + group + ";user=" + user + ";password=" + password
                   + ";encrypt=false;trustServerCertificate=true;loginTimeout=30;";

        System.out.println("Connecting to cs3380" + group + " on uranium...");
        conn = DriverManager.getConnection(url);
        conn.setAutoCommit(false);
        System.out.println("Connected.\n");

        if (args.length > 0 && args[0].equals("--delete")) deleteAll();

        populateCompetitions();
        populateClubs();
        populatePlayers();
        populateGames();
        populateAppearances();
        populateClubGames();
        populateGameEvents();
        populatePlayerValuations();
        populateTransfers();

        conn.close();
        System.out.println("\nDone! Database populated successfully.");
    }

    // ── Delete all ────────────────────────────────────────────────────────────
    private static void deleteAll() throws SQLException {
        System.out.println("Deleting all existing data...");
        String[] tables = {"transfers","player_valuations","game_events",
                           "club_games","appearances","games","players","clubs","competitions"};
        Statement st = conn.createStatement();
        for (String t : tables) { st.executeUpdate("DELETE FROM " + t); System.out.println("  Cleared " + t); }
        conn.commit();
        System.out.println("All data cleared.\n");
    }

    // ── CSV streaming reader ──────────────────────────────────────────────────
    /** Opens a CSV and returns a BufferedReader positioned after the header line.
     *  The caller gets the headers array and must close the reader. */
    private static BufferedReader openCSV(String filename, String[] headersOut) throws IOException {
        String path = "data" + File.separator + filename;
        File file = new File(path);
        if (!file.exists()) { System.out.println("  WARNING: " + path + " not found."); return null; }
        BufferedReader br = new BufferedReader(new FileReader(file), 1 << 16);
        String headerLine = br.readLine();
        if (headerLine == null) { br.close(); return null; }
        String[] h = parseLine(headerLine);
        for (int i = 0; i < h.length; i++) headersOut[i] = h[i].trim();
        headersOut[h.length] = null; // sentinel
        return br;
    }

    /** Parse one CSV line into a map using the given headers array. */
    private static Map<String,String> lineToMap(String line, String[] headers) {
        String[] vals = parseLine(line);
        Map<String,String> row = new HashMap<>();
        for (int i = 0; i < headers.length && headers[i] != null; i++)
            row.put(headers[i], i < vals.length ? vals[i].trim() : "");
        return row;
    }

    private static String[] parseLine(String line) {
        List<String> fields = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') { inQuotes = !inQuotes; }
            else if (c == ',' && !inQuotes) { fields.add(sb.toString()); sb = new StringBuilder(); }
            else { sb.append(c); }
        }
        fields.add(sb.toString());
        return fields.toArray(new String[0]);
    }

    // ── Safe helpers ──────────────────────────────────────────────────────────
    private static String safeStr(String v, int max) {
        if (v==null||v.isEmpty()||v.equals("NA")||v.equals("nan")) return null;
        return v.length()>max ? v.substring(0,max) : v;
    }
    private static Integer safeInt(String v) {
        if (v==null||v.isEmpty()||v.equals("NA")||v.equals("nan")) return null;
        try { return (int)Double.parseDouble(v); } catch(NumberFormatException e){ return null; }
    }
    private static Long safeLong(String v) {
        if (v==null||v.isEmpty()||v.equals("NA")||v.equals("nan")) return null;
        try { return (long)Double.parseDouble(v); } catch(NumberFormatException e){ return null; }
    }
    private static String safeDate(String v) {
        if (v==null||v.isEmpty()||v.equals("NA")||v.equals("nan")) return null;
        try { String d=v.split("T")[0].split(" ")[0]; if(d.matches("\\d{4}-\\d{2}-\\d{2}")) return d; }
        catch(Exception e){ }
        return null;
    }
    private static void setStr(PreparedStatement ps,int i,String v) throws SQLException {
        if(v==null) ps.setNull(i,Types.VARCHAR); else ps.setString(i,v);
    }
    private static void setInt(PreparedStatement ps,int i,Integer v) throws SQLException {
        if(v==null) ps.setNull(i,Types.INTEGER); else ps.setInt(i,v);
    }
    private static void setLong(PreparedStatement ps,int i,Long v) throws SQLException {
        if(v==null) ps.setNull(i,Types.BIGINT); else ps.setLong(i,v);
    }
    private static void setDate(PreparedStatement ps,int i,String v) throws SQLException {
        if(v==null) ps.setNull(i,Types.DATE); else ps.setDate(i,java.sql.Date.valueOf(v));
    }

    // ── Populators ────────────────────────────────────────────────────────────
    private static void populateCompetitions() throws Exception {
        System.out.println("Loading competitions...");
        String[] headers = new String[50];
        BufferedReader br = openCSV("competitions.csv", headers);
        if (br == null) { System.out.println("  Inserted 0 rows into competitions"); return; }
        String sql = "INSERT INTO competitions VALUES (?,?,?,?,?)";
        PreparedStatement ps = conn.prepareStatement(sql);
        int count = 0; String line;
        while ((line = br.readLine()) != null) {
            Map<String,String> r = lineToMap(line, headers);
            String id = safeStr(r.get("competition_id"),20);
            if (id==null || !validCompIds.contains(id)) continue;
            ps.setString(1,id);
            setStr(ps,2,safeStr(r.get("name"),100));
            setStr(ps,3,safeStr(r.get("type"),30));
            setStr(ps,4,safeStr(r.get("country_name"),80));
            setStr(ps,5,safeStr(r.get("confederation"),10));
            ps.addBatch(); count++;
        }
        br.close(); ps.executeBatch(); conn.commit();
        System.out.println("  Inserted " + count + " rows into competitions");
        ps.close();
    }

    private static void populateClubs() throws Exception {
        System.out.println("Loading clubs...");
        String[] headers = new String[50];
        BufferedReader br = openCSV("clubs.csv", headers);
        if (br == null) { System.out.println("  Inserted 0 rows into clubs"); return; }
        String sql = "INSERT INTO clubs VALUES (?,?,?,?,?,?)";
        PreparedStatement ps = conn.prepareStatement(sql);
        int count = 0; String line;
        while ((line = br.readLine()) != null) {
            Map<String,String> r = lineToMap(line, headers);
            String comp = safeStr(r.get("domestic_competition_id"),20);
            if (!validCompIds.contains(comp)) continue;
            Integer id = safeInt(r.get("club_id"));
            if (id==null) continue;
            ps.setInt(1,id);
            setStr(ps,2,safeStr(r.get("name"),100));
            setStr(ps,3,comp);
            setInt(ps,4,safeInt(r.get("squad_size")));
            setStr(ps,5,safeStr(r.get("stadium_name"),100));
            setStr(ps,6,safeStr(r.get("coach_name"),100));
            ps.addBatch(); validClubIds.add(id); count++;
        }
        br.close(); ps.executeBatch(); conn.commit();
        System.out.println("  Inserted " + count + " rows into clubs");
        ps.close();
    }

    private static void populatePlayers() throws Exception {
        System.out.println("Loading players...");
        String[] headers = new String[50];
        BufferedReader br = openCSV("players.csv", headers);
        if (br == null) { System.out.println("  Inserted 0 rows into players"); return; }
        String sql = "INSERT INTO players VALUES (?,?,?,?,?,?,?,?,?)";
        PreparedStatement ps = conn.prepareStatement(sql);
        int count = 0; String line;
        while ((line = br.readLine()) != null) {
            Map<String,String> r = lineToMap(line, headers);
            Integer id = safeInt(r.get("player_id"));
            if (id==null) continue;
            Integer clubId = safeInt(r.get("current_club_id"));
            if (clubId!=null && !validClubIds.contains(clubId)) continue;
            ps.setInt(1,id);
            String name = safeStr(r.get("name"),120);
            ps.setString(2, name!=null ? name : "Unknown");
            setInt(ps,3,clubId);
            setDate(ps,4,safeDate(r.get("date_of_birth")));
            setStr(ps,5,safeStr(r.get("position"),30));
            setStr(ps,6,safeStr(r.get("foot"),5));
            setInt(ps,7,safeInt(r.get("height_in_cm")));
            setLong(ps,8,safeLong(r.get("market_value_in_eur")));
            setStr(ps,9,safeStr(r.get("country_of_citizenship"),80));
            ps.addBatch(); validPlayerIds.add(id); count++;
        }
        br.close(); ps.executeBatch(); conn.commit();
        System.out.println("  Inserted " + count + " rows into players");
        ps.close();
    }

    private static void populateGames() throws Exception {
        System.out.println("Loading games...");
        String[] headers = new String[50];
        BufferedReader br = openCSV("games.csv", headers);
        if (br == null) { System.out.println("  Inserted 0 rows into games"); return; }
        String sql = "INSERT INTO games VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
        PreparedStatement ps = conn.prepareStatement(sql);
        int count = 0; String line;
        while ((line = br.readLine()) != null) {
            Map<String,String> r = lineToMap(line, headers);
            String comp = safeStr(r.get("competition_id"),20);
            if (!validCompIds.contains(comp)) continue;
            Integer id=safeInt(r.get("game_id")), homeId=safeInt(r.get("home_club_id")),
                    awayId=safeInt(r.get("away_club_id")), season=safeInt(r.get("season"));
            String date=safeDate(r.get("date"));
            if (id==null||homeId==null||awayId==null||date==null||season==null) continue;
            if (!validClubIds.contains(homeId)||!validClubIds.contains(awayId)) continue;
            ps.setInt(1,id); ps.setString(2,comp); ps.setInt(3,season);
            setStr(ps,4,safeStr(r.get("round"),30));
            ps.setDate(5,java.sql.Date.valueOf(date));
            ps.setInt(6,homeId); ps.setInt(7,awayId);
            setInt(ps,8,safeInt(r.get("home_club_goals")));
            setInt(ps,9,safeInt(r.get("away_club_goals")));
            setStr(ps,10,safeStr(r.get("stadium"),100));
            setStr(ps,11,safeStr(r.get("referee"),100));
            setInt(ps,12,safeInt(r.get("attendance")));
            ps.addBatch(); validGameIds.add(id); count++;
        }
        br.close(); ps.executeBatch(); conn.commit();
        System.out.println("  Inserted " + count + " rows into games");
        ps.close();
    }

    // Stream line-by-line, batch every 500 rows
    private static void populateAppearances() throws Exception {
        System.out.println("Loading appearances (this may take a few minutes)...");
        String[] headers = new String[50];
        BufferedReader br = openCSV("appearances.csv", headers);
        if (br == null) { System.out.println("  Inserted 0 rows into appearances"); return; }
        String sql = "INSERT INTO appearances "
                   + "(game_id,player_id,player_club_id,date,yellow_cards,red_cards,goals,assists,minutes_played) "
                   + "VALUES (?,?,?,?,?,?,?,?,?)";
        PreparedStatement ps = conn.prepareStatement(sql);
        int count=0, batch=0; String line;
        while ((line = br.readLine()) != null) {
            Map<String,String> r = lineToMap(line, headers);
            Integer gameId=safeInt(r.get("game_id")), playerId=safeInt(r.get("player_id"));
            if (gameId==null||!validGameIds.contains(gameId)) continue;
            if (playerId==null||!validPlayerIds.contains(playerId)) continue;
            ps.setInt(1,gameId); ps.setInt(2,playerId);
            setInt(ps,3,safeInt(r.get("player_club_id")));
            setDate(ps,4,safeDate(r.get("date")));
            Integer yc=safeInt(r.get("yellow_cards")), rc=safeInt(r.get("red_cards")),
                    g=safeInt(r.get("goals")), a=safeInt(r.get("assists")),
                    m=safeInt(r.get("minutes_played"));
            ps.setInt(5,yc!=null?yc:0); ps.setInt(6,rc!=null?rc:0);
            ps.setInt(7,g!=null?g:0);   ps.setInt(8,a!=null?a:0);
            ps.setInt(9,m!=null?m:0);
            ps.addBatch(); count++; batch++;
            if (batch==500) { ps.executeBatch(); conn.commit(); batch=0; System.out.print("  "+count+" rows...\r"); }
        }
        if (batch>0) { ps.executeBatch(); conn.commit(); }
        br.close();
        System.out.println("  Inserted " + count + " rows into appearances     ");
        ps.close();
    }

    private static void populateClubGames() throws Exception {
        System.out.println("Loading club_games...");
        String[] headers = new String[50];
        BufferedReader br = openCSV("club_games.csv", headers);
        if (br == null) { System.out.println("  Inserted 0 rows into club_games"); return; }
        String sql = "INSERT INTO club_games VALUES (?,?,?,?,?,?,?,?)";
        PreparedStatement ps = conn.prepareStatement(sql);
        int count=0, batch=0; String line;
        Set<String> seen = new HashSet<>();
        while ((line = br.readLine()) != null) {
            Map<String,String> r = lineToMap(line, headers);
            Integer gameId=safeInt(r.get("game_id")), clubId=safeInt(r.get("club_id"));
            if (gameId==null||clubId==null) continue;
            if (!validGameIds.contains(gameId)||!validClubIds.contains(clubId)) continue;
            String key=gameId+"_"+clubId; if(seen.contains(key)) continue; seen.add(key);
            Integer oppId=safeInt(r.get("opponent_id"));
            ps.setInt(1,gameId); ps.setInt(2,clubId);
            setInt(ps,3,oppId!=null&&validClubIds.contains(oppId)?oppId:null);
            String h=r.get("hosting"); ps.setBoolean(4,"1".equals(h)||"True".equalsIgnoreCase(h));
            Integer og=safeInt(r.get("own_goals")), ogc=safeInt(r.get("own_goals_conceded"));
            ps.setInt(5,og!=null?og:0); ps.setInt(6,ogc!=null?ogc:0);
            setStr(ps,7,safeStr(r.get("own_manager_name"),100));
            setInt(ps,8,safeInt(r.get("is_win")));
            ps.addBatch(); count++; batch++;
            if (batch==500) { ps.executeBatch(); conn.commit(); batch=0; }
        }
        if (batch>0) { ps.executeBatch(); conn.commit(); }
        br.close();
        System.out.println("  Inserted " + count + " rows into club_games");
        ps.close();
    }

    private static void populateGameEvents() throws Exception {
        System.out.println("Loading game_events...");
        String[] headers = new String[50];
        BufferedReader br = openCSV("game_events.csv", headers);
        if (br == null) { System.out.println("  Inserted 0 rows into game_events"); return; }
        String sql = "INSERT INTO game_events VALUES (?,?,?,?,?,?,?,?)";
        PreparedStatement ps = conn.prepareStatement(sql);
        int count=0, batch=0; String line;
        Set<String> seen = new HashSet<>();
        while ((line = br.readLine()) != null) {
            Map<String,String> r = lineToMap(line, headers);
            Integer gameId=safeInt(r.get("game_id"));
            if (gameId==null||!validGameIds.contains(gameId)) continue;
            Integer playerId=safeInt(r.get("player_id")), playerIn=safeInt(r.get("player_in_id")),
                    clubId=safeInt(r.get("club_id"));
            if (playerId!=null&&!validPlayerIds.contains(playerId)) continue;
            if (playerIn!=null&&!validPlayerIds.contains(playerIn)) playerIn=null;
            String evtId=safeStr(r.get("game_event_id"),50);
            if (evtId==null||seen.contains(evtId)) continue; seen.add(evtId);
            ps.setString(1,evtId); ps.setInt(2,gameId);
            setInt(ps,3,safeInt(r.get("minute")));
            setStr(ps,4,safeStr(r.get("type"),30));
            setInt(ps,5,clubId!=null&&validClubIds.contains(clubId)?clubId:null);
            setInt(ps,6,playerId); setInt(ps,7,playerIn);
            setStr(ps,8,safeStr(r.get("description"),200));
            ps.addBatch(); count++; batch++;
            if (batch==500) { ps.executeBatch(); conn.commit(); batch=0; }
        }
        if (batch>0) { ps.executeBatch(); conn.commit(); }
        br.close();
        System.out.println("  Inserted " + count + " rows into game_events");
        ps.close();
    }

    private static void populatePlayerValuations() throws Exception {
        System.out.println("Loading player_valuations...");
        String[] headers = new String[50];
        BufferedReader br = openCSV("player_valuations.csv", headers);
        if (br == null) { System.out.println("  Inserted 0 rows into player_valuations"); return; }
        String sql = "INSERT INTO player_valuations VALUES (?,?,?,?)";
        PreparedStatement ps = conn.prepareStatement(sql);
        int count=0, batch=0; String line;
        Set<String> seen = new HashSet<>();
        while ((line = br.readLine()) != null) {
            Map<String,String> r = lineToMap(line, headers);
            Integer pid=safeInt(r.get("player_id")); String dt=safeDate(r.get("date"));
            if (pid==null||dt==null||!validPlayerIds.contains(pid)) continue;
            String key=pid+"_"+dt; if(seen.contains(key)) continue; seen.add(key);
            Integer clubId=safeInt(r.get("current_club_id"));
            ps.setInt(1,pid); ps.setDate(2,java.sql.Date.valueOf(dt));
            setLong(ps,3,safeLong(r.get("market_value_in_eur")));
            setInt(ps,4,clubId!=null&&validClubIds.contains(clubId)?clubId:null);
            ps.addBatch(); count++; batch++;
            if (batch==500) { ps.executeBatch(); conn.commit(); batch=0; }
        }
        if (batch>0) { ps.executeBatch(); conn.commit(); }
        br.close();
        System.out.println("  Inserted " + count + " rows into player_valuations");
        ps.close();
    }

    private static void populateTransfers() throws Exception {
        System.out.println("Loading transfers...");
        String[] headers = new String[50];
        BufferedReader br = openCSV("transfers.csv", headers);
        if (br == null) { System.out.println("  Inserted 0 rows into transfers"); return; }
        String sql = "INSERT INTO transfers "
                   + "(player_id,transfer_date,season,from_club_id,to_club_id,"
                   + "from_club_name,to_club_name,transfer_fee,market_value_in_eur) "
                   + "VALUES (?,?,?,?,?,?,?,?,?)";
        PreparedStatement ps = conn.prepareStatement(sql);
        int count=0, batch=0; String line;
        while ((line = br.readLine()) != null) {
            Map<String,String> r = lineToMap(line, headers);
            Integer pid=safeInt(r.get("player_id"));
            if (pid==null||!validPlayerIds.contains(pid)) continue;
            Integer fromId=safeInt(r.get("from_club_id")), toId=safeInt(r.get("to_club_id"));
            ps.setInt(1,pid);
            setDate(ps,2,safeDate(r.get("transfer_date")));
            setInt(ps,3,safeInt(r.get("transfer_season")));
            setInt(ps,4,fromId!=null&&validClubIds.contains(fromId)?fromId:null);
            setInt(ps,5,toId!=null&&validClubIds.contains(toId)?toId:null);
            setStr(ps,6,safeStr(r.get("from_club_name"),100));
            setStr(ps,7,safeStr(r.get("to_club_name"),100));
            setLong(ps,8,safeLong(r.get("transfer_fee")));
            setLong(ps,9,safeLong(r.get("market_value_in_eur")));
            ps.addBatch(); count++; batch++;
            if (batch==500) { ps.executeBatch(); conn.commit(); batch=0; }
        }
        if (batch>0) { ps.executeBatch(); conn.commit(); }
        br.close();
        System.out.println("  Inserted " + count + " rows into transfers");
        ps.close();
    }
}
