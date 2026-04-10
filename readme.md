# COMP 3380 — Football Database
## Premier League & La Liga (Transfermarkt)

---

## Dataset
Source: https://www.kaggle.com/datasets/davidcariboo/player-scores  
Filtered to: **English Premier League (GB1)** and **Spanish La Liga (ES1)**

---

## Files

| File | Description |
|------|-------------|
| `schema.sql`     | Creates all 9 tables on uranium |
| `populate.py`    | Loads filtered CSVs into the database |
| `FootballDB.java`| Java CLI interface (15 queries + browse + delete) |
| `auth.cfg`       | Your uranium credentials (edit this) |
| `makefile`       | Build and run commands |
| `mssql-jdbc-11.2.0.jre11.jar` | JDBC driver for SQL Server |

---

## Setup Instructions

### Step 1 — Edit auth.cfg
Fill in your credentials:
```
username=your_umnetid
password=your_password
group=XX          ← replace XX with your group number (e.g. 05)
```

### Step 2 — Create the tables on uranium
Connect to uranium using SQL Server Management Studio (or any SQL client):
- Server: `uranium.cs.umanitoba.ca`
- Database: `cs3380XX` (replace XX with your group number)
- Authentication: SQL Server Authentication

Then run `schema.sql` in its entirety. This drops and recreates all 9 tables.

### Step 3 — Download the dataset CSVs
Download from Kaggle and place the following files in a folder called `data/`:
```
data/
  competitions.csv
  clubs.csv
  players.csv
  games.csv
  appearances.csv
  club_games.csv
  game_events.csv
  player_valuations.csv
  transfers.csv
```

### Step 4 — Populate the database
Run on aviary (or any machine with Python 3 + pyodbc):
```bash
pip install pyodbc pandas
python populate.py --user YOUR_USERNAME --password YOUR_PASSWORD --group XX
```

To delete all data and repopulate from scratch:
```bash
python populate.py --user YOUR_USERNAME --password YOUR_PASSWORD --group XX --delete
```

### Step 5 — Compile and run the interface (on aviary)
```bash
make build
make run
```

Or manually:
```bash
javac -cp .:mssql-jdbc-11.2.0.jre11.jar FootballDB.java
java  -cp .:mssql-jdbc-11.2.0.jre11.jar FootballDB
```

---

## Interface — Available Queries

### Player Queries
1. **Top scorers in a season** — choose league, season, and N
2. **Player career stats** — search by player name
3. **Top assisters in a season** — choose league, season, and N
4. **Market value history** — search by player name
5. **Most disciplinary cards** — yellow, red, or both

### Club Queries
6. **Club season summary** — full W/D/L table with points and GD
7. **Top clubs by total goals scored** — across all seasons
8. **Most expensive transfers involving a club** — search by club name

### Match Queries
9. **Highest scoring games** — all time, top N
10. **Head-to-head record** — any two clubs
11. **Games with most red cards** — top N

### Advanced Queries
12. **Cross-league transfers** — players who moved between PL and La Liga
13. **Top scorer per club in a season** — ranked by club using window functions
14. **League comparison** — average goals per game by league and season
15. **Peak market value** — players ranked by career peak valuation

### Browse / Management
16. **Browse clubs** — filter by league or show all
17. **Browse players by club** — search by club name
18. **Delete all data** — requires typing YES to confirm

---

## SQL Injection Protection
All user string inputs are passed via **PreparedStatement parameters** (`?` placeholders).  
The only exception is the table names in the delete operation — these are hardcoded in the Java source and never derived from user input.  
Competition ID inputs (GB1/ES1) are validated against a whitelist before use.

---

## Notes
- The JDBC driver (`mssql-jdbc-11.2.0.jre11.jar`) is included — no install needed on aviary.
- Java 11+ is available on aviary by default.
- If you see connection errors, check that your password in `auth.cfg` does not contain special characters that need escaping.
