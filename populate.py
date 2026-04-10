"""
populate.py
COMP 3380 - Football Database Population Script
Filters Transfermarkt CSVs to Premier League (GB1) and La Liga (ES1) only,
then inserts into SQL Server on uranium.cs.umanitoba.ca

Requirements:
    pip install pyodbc pandas

Usage:
    python populate.py --user YOUR_USERNAME --password YOUR_PASSWORD --group XX
    python populate.py --user YOUR_USERNAME --password YOUR_PASSWORD --group XX --delete
"""

import argparse
import pyodbc
import pandas as pd
import os
import sys

# ── Leagues we care about ─────────────────────────────────────────────────────
TARGET_COMPS = {'GB1', 'ES1'}

# ── CLI args ──────────────────────────────────────────────────────────────────
parser = argparse.ArgumentParser(description='Populate COMP3380 football database')
parser.add_argument('--user',     required=True,  help='uranium username')
parser.add_argument('--password', required=True,  help='uranium password')
parser.add_argument('--group',    required=True,  help='group number e.g. 05')
parser.add_argument('--data',     default='data', help='folder containing CSV files')
parser.add_argument('--delete',   action='store_true', help='delete all data and re-populate')
args = parser.parse_args()

DB = f'cs3380{args.group.zfill(2)}'
CONN_STR = (
    f'DRIVER={{ODBC Driver 17 for SQL Server}};'
    f'SERVER=uranium.cs.umanitoba.ca,1433;'
    f'DATABASE={DB};'
    f'UID={args.user};'
    f'PWD={args.password};'
    f'TrustServerCertificate=yes;'
)

# ── Connect ───────────────────────────────────────────────────────────────────
print(f'Connecting to {DB} on uranium...')
try:
    conn = pyodbc.connect(CONN_STR)
    conn.autocommit = False
    cursor = conn.cursor()
    print('Connected.')
except Exception as e:
    print(f'Connection failed: {e}')
    sys.exit(1)

# ── Delete helper ─────────────────────────────────────────────────────────────
def delete_all():
    print('Deleting all data...')
    tables = [
        'transfers', 'player_valuations', 'game_events',
        'club_games', 'appearances', 'games',
        'players', 'clubs', 'competitions'
    ]
    for t in tables:
        cursor.execute(f'DELETE FROM {t}')
        print(f'  Cleared {t}')
    conn.commit()
    print('All data deleted.')

# ── CSV loading helpers ───────────────────────────────────────────────────────
def load_csv(filename):
    path = os.path.join(args.data, filename)
    if not os.path.exists(path):
        print(f'  WARNING: {path} not found, skipping.')
        return pd.DataFrame()
    df = pd.read_csv(path, low_memory=False)
    return df

def safe_int(val):
    try:
        if pd.isna(val): return None
        return int(val)
    except: return None

def safe_str(val, maxlen=None):
    if pd.isna(val): return None
    s = str(val).strip()
    if maxlen: s = s[:maxlen]
    return s if s else None

def safe_date(val):
    try:
        if pd.isna(val): return None
        return str(pd.to_datetime(val).date())
    except: return None

def bulk_insert(sql, rows, table_name):
    if not rows:
        print(f'  No rows for {table_name}, skipping.')
        return
    batch = 500
    total = 0
    for i in range(0, len(rows), batch):
        cursor.executemany(sql, rows[i:i+batch])
        total += len(rows[i:i+batch])
    conn.commit()
    print(f'  Inserted {total} rows into {table_name}')

# ── Main population ───────────────────────────────────────────────────────────
if args.delete:
    delete_all()

print('\nLoading and filtering CSVs...')

# 1. competitions
df_comp = load_csv('competitions.csv')
if not df_comp.empty:
    df_comp = df_comp[df_comp['competition_id'].isin(TARGET_COMPS)]
    rows = []
    for _, r in df_comp.iterrows():
        rows.append((
            safe_str(r.get('competition_id'), 20),
            safe_str(r.get('name'), 100),
            safe_str(r.get('type'), 30) or 'domestic_league',
            safe_str(r.get('country_name'), 80),
            safe_str(r.get('confederation'), 10),
        ))
    bulk_insert(
        'INSERT INTO competitions VALUES (?,?,?,?,?)', rows, 'competitions')

# 2. clubs
df_clubs = load_csv('clubs.csv')
if not df_clubs.empty:
    df_clubs = df_clubs[df_clubs['domestic_competition_id'].isin(TARGET_COMPS)]
    rows = []
    for _, r in df_clubs.iterrows():
        rows.append((
            safe_int(r.get('club_id')),
            safe_str(r.get('name'), 100),
            safe_str(r.get('domestic_competition_id'), 20),
            safe_int(r.get('squad_size')),
            safe_str(r.get('stadium_name'), 100),
            safe_str(r.get('coach_name'), 100),
        ))
    bulk_insert(
        'INSERT INTO clubs VALUES (?,?,?,?,?,?)', rows, 'clubs')
    valid_club_ids = set(df_clubs['club_id'].dropna().astype(int))

# 3. players
df_players = load_csv('players.csv')
if not df_players.empty:
    df_players = df_players[
        df_players['current_club_id'].isin(valid_club_ids) |
        df_players['current_club_id'].isna()
    ]
    rows = []
    for _, r in df_players.iterrows():
        rows.append((
            safe_int(r.get('player_id')),
            safe_str(r.get('name'), 120) or 'Unknown',
            safe_int(r.get('current_club_id')),
            safe_date(r.get('date_of_birth')),
            safe_str(r.get('position'), 30),
            safe_str(r.get('foot'), 5),
            safe_int(r.get('height_in_cm')),
            safe_int(r.get('market_value_in_eur')),
            safe_str(r.get('country_of_citizenship'), 80),
        ))
    bulk_insert(
        'INSERT INTO players VALUES (?,?,?,?,?,?,?,?,?)', rows, 'players')
    valid_player_ids = set(df_players['player_id'].dropna().astype(int))

# 4. games
df_games = load_csv('games.csv')
if not df_games.empty:
    df_games = df_games[df_games['competition_id'].isin(TARGET_COMPS)]
    rows = []
    for _, r in df_games.iterrows():
        rows.append((
            safe_int(r.get('game_id')),
            safe_str(r.get('competition_id'), 20),
            safe_int(r.get('season')),
            safe_str(r.get('round'), 30),
            safe_date(r.get('date')),
            safe_int(r.get('home_club_id')),
            safe_int(r.get('away_club_id')),
            safe_int(r.get('home_club_goals')),
            safe_int(r.get('away_club_goals')),
            safe_str(r.get('stadium'), 100),
            safe_str(r.get('referee'), 100),
            safe_int(r.get('attendance')),
        ))
    bulk_insert(
        'INSERT INTO games VALUES (?,?,?,?,?,?,?,?,?,?,?,?)', rows, 'games')
    valid_game_ids = set(df_games['game_id'].dropna().astype(int))

# 5. appearances
df_app = load_csv('appearances.csv')
if not df_app.empty:
    df_app = df_app[df_app['game_id'].isin(valid_game_ids)]
    rows = []
    for _, r in df_app.iterrows():
        rows.append((
            safe_int(r.get('game_id')),
            safe_int(r.get('player_id')),
            safe_int(r.get('player_club_id')),
            safe_date(r.get('date')),
            safe_int(r.get('yellow_cards')) or 0,
            safe_int(r.get('red_cards')) or 0,
            safe_int(r.get('goals')) or 0,
            safe_int(r.get('assists')) or 0,
            safe_int(r.get('minutes_played')) or 0,
        ))
    bulk_insert(
        'INSERT INTO appearances (game_id,player_id,player_club_id,date,'
        'yellow_cards,red_cards,goals,assists,minutes_played) VALUES (?,?,?,?,?,?,?,?,?)',
        rows, 'appearances')

# 6. club_games
df_cg = load_csv('club_games.csv')
if not df_cg.empty:
    df_cg = df_cg[df_cg['game_id'].isin(valid_game_ids)]
    rows = []
    for _, r in df_cg.iterrows():
        rows.append((
            safe_int(r.get('game_id')),
            safe_int(r.get('club_id')),
            safe_int(r.get('opponent_id')),
            1 if str(r.get('hosting','0')) in ('1','True','true') else 0,
            safe_int(r.get('own_goals')) or 0,
            safe_int(r.get('own_goals_conceded')) or 0,
            safe_str(r.get('own_manager_name'), 100),
            safe_int(r.get('is_win')),
        ))
    bulk_insert(
        'INSERT INTO club_games VALUES (?,?,?,?,?,?,?,?)', rows, 'club_games')

# 7. game_events
df_ge = load_csv('game_events.csv')
if not df_ge.empty:
    df_ge = df_ge[df_ge['game_id'].isin(valid_game_ids)]
    rows = []
    for _, r in df_ge.iterrows():
        pid    = safe_int(r.get('player_id'))
        pin_id = safe_int(r.get('player_in_id'))
        cid    = safe_int(r.get('club_id'))
        # skip if FK references unknown player/club
        if pid and pid not in valid_player_ids: continue
        if pin_id and pin_id not in valid_player_ids: continue
        rows.append((
            safe_str(r.get('game_event_id'), 50) or str(_),
            safe_int(r.get('game_id')),
            safe_int(r.get('minute')),
            safe_str(r.get('type'), 30),
            cid,
            pid,
            pin_id,
            safe_str(r.get('description'), 200),
        ))
    bulk_insert(
        'INSERT INTO game_events VALUES (?,?,?,?,?,?,?,?)', rows, 'game_events')

# 8. player_valuations
df_pv = load_csv('player_valuations.csv')
if not df_pv.empty:
    df_pv = df_pv[df_pv['player_id'].isin(valid_player_ids)]
    rows = []
    seen = set()
    for _, r in df_pv.iterrows():
        pid  = safe_int(r.get('player_id'))
        dt   = safe_date(r.get('date'))
        key  = (pid, dt)
        if key in seen or pid is None or dt is None: continue
        seen.add(key)
        cid = safe_int(r.get('current_club_id'))
        if cid not in valid_club_ids: cid = None
        rows.append((pid, dt, safe_int(r.get('market_value_in_eur')), cid))
    bulk_insert(
        'INSERT INTO player_valuations VALUES (?,?,?,?)', rows, 'player_valuations')

# 9. transfers
df_tr = load_csv('transfers.csv')
if not df_tr.empty:
    df_tr = df_tr[df_tr['player_id'].isin(valid_player_ids)]
    rows = []
    for _, r in df_tr.iterrows():
        fid = safe_int(r.get('from_club_id'))
        tid = safe_int(r.get('to_club_id'))
        rows.append((
            safe_int(r.get('player_id')),
            safe_date(r.get('transfer_date')),
            safe_int(r.get('transfer_season')),
            fid if fid in valid_club_ids else None,
            tid if tid in valid_club_ids else None,
            safe_str(r.get('from_club_name'), 100),
            safe_str(r.get('to_club_name'), 100),
            safe_int(r.get('transfer_fee')),
            safe_int(r.get('market_value_in_eur')),
        ))
    bulk_insert(
        'INSERT INTO transfers (player_id,transfer_date,season,from_club_id,to_club_id,'
        'from_club_name,to_club_name,transfer_fee,market_value_in_eur) VALUES (?,?,?,?,?,?,?,?,?)',
        rows, 'transfers')

cursor.close()
conn.close()
print('\nDone! Database populated successfully.')
