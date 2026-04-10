-- ============================================================
-- COMP 3380 - Group Project
-- Football Database: Premier League & La Liga (Transfermarkt)
-- schema.sql - Run this on uranium.cs.umanitoba.ca
-- ============================================================

-- ── Drop tables in reverse FK order ──────────────────────────────────────────
DROP TABLE IF EXISTS transfers;
DROP TABLE IF EXISTS player_valuations;
DROP TABLE IF EXISTS game_events;
DROP TABLE IF EXISTS club_games;
DROP TABLE IF EXISTS appearances;
DROP TABLE IF EXISTS games;
DROP TABLE IF EXISTS players;
DROP TABLE IF EXISTS clubs;
DROP TABLE IF EXISTS competitions;

-- ── competitions ─────────────────────────────────────────────────────────────
CREATE TABLE competitions (
    competition_id   VARCHAR(20)  NOT NULL,
    name             VARCHAR(100) NOT NULL,
    type             VARCHAR(30)  NOT NULL,
    country_name     VARCHAR(80),
    confederation    VARCHAR(10),
    CONSTRAINT pk_competitions PRIMARY KEY (competition_id)
);

-- ── clubs ─────────────────────────────────────────────────────────────────────
CREATE TABLE clubs (
    club_id                   INT          NOT NULL,
    name                      VARCHAR(100) NOT NULL,
    domestic_competition_id   VARCHAR(20),
    squad_size                INT,
    stadium_name              VARCHAR(100),
    coach_name                VARCHAR(100),
    CONSTRAINT pk_clubs PRIMARY KEY (club_id),
    CONSTRAINT fk_clubs_comp FOREIGN KEY (domestic_competition_id)
        REFERENCES competitions(competition_id)
);

-- ── players ───────────────────────────────────────────────────────────────────
CREATE TABLE players (
    player_id                INT          NOT NULL,
    name                     VARCHAR(120) NOT NULL,
    current_club_id          INT,
    date_of_birth            DATE,
    position                 VARCHAR(30),
    foot                     VARCHAR(5),
    height_in_cm             INT,
    market_value_in_eur      BIGINT,
    country_of_citizenship   VARCHAR(80),
    CONSTRAINT pk_players PRIMARY KEY (player_id),
    CONSTRAINT fk_players_club FOREIGN KEY (current_club_id)
        REFERENCES clubs(club_id)
);

-- ── games ─────────────────────────────────────────────────────────────────────
CREATE TABLE games (
    game_id           INT          NOT NULL,
    competition_id    VARCHAR(20)  NOT NULL,
    season            INT          NOT NULL,
    round             VARCHAR(30),
    date              DATE         NOT NULL,
    home_club_id      INT          NOT NULL,
    away_club_id      INT          NOT NULL,
    home_club_goals   INT,
    away_club_goals   INT,
    stadium           VARCHAR(100),
    referee           VARCHAR(100),
    attendance        INT,
    CONSTRAINT pk_games PRIMARY KEY (game_id),
    CONSTRAINT fk_games_comp    FOREIGN KEY (competition_id) REFERENCES competitions(competition_id),
    CONSTRAINT fk_games_home    FOREIGN KEY (home_club_id)   REFERENCES clubs(club_id),
    CONSTRAINT fk_games_away    FOREIGN KEY (away_club_id)   REFERENCES clubs(club_id)
);

-- ── appearances ───────────────────────────────────────────────────────────────
CREATE TABLE appearances (
    appearance_id    INT  NOT NULL IDENTITY(1,1),
    game_id          INT  NOT NULL,
    player_id        INT  NOT NULL,
    player_club_id   INT,
    date             DATE,
    yellow_cards     INT  DEFAULT 0,
    red_cards        INT  DEFAULT 0,
    goals            INT  DEFAULT 0,
    assists          INT  DEFAULT 0,
    minutes_played   INT  DEFAULT 0,
    CONSTRAINT pk_appearances PRIMARY KEY (appearance_id),
    CONSTRAINT fk_app_game   FOREIGN KEY (game_id)        REFERENCES games(game_id),
    CONSTRAINT fk_app_player FOREIGN KEY (player_id)      REFERENCES players(player_id),
    CONSTRAINT fk_app_club   FOREIGN KEY (player_club_id) REFERENCES clubs(club_id)
);

-- ── club_games ────────────────────────────────────────────────────────────────
CREATE TABLE club_games (
    game_id           INT          NOT NULL,
    club_id           INT          NOT NULL,
    opponent_id       INT,
    hosting           BIT          DEFAULT 0,
    goals             INT          DEFAULT 0,
    goals_conceded    INT          DEFAULT 0,
    own_manager_name  VARCHAR(100),
    is_win            SMALLINT,
    CONSTRAINT pk_club_games PRIMARY KEY (game_id, club_id),
    CONSTRAINT fk_cg_game     FOREIGN KEY (game_id)     REFERENCES games(game_id),
    CONSTRAINT fk_cg_club     FOREIGN KEY (club_id)     REFERENCES clubs(club_id),
    CONSTRAINT fk_cg_opponent FOREIGN KEY (opponent_id) REFERENCES clubs(club_id)
);

-- ── game_events ───────────────────────────────────────────────────────────────
CREATE TABLE game_events (
    game_event_id    VARCHAR(50)  NOT NULL,
    game_id          INT          NOT NULL,
    minute           INT,
    type             VARCHAR(30),
    club_id          INT,
    player_id        INT,
    player_in_id     INT,
    description      VARCHAR(200),
    CONSTRAINT pk_game_events  PRIMARY KEY (game_event_id),
    CONSTRAINT fk_ge_game      FOREIGN KEY (game_id)      REFERENCES games(game_id),
    CONSTRAINT fk_ge_club      FOREIGN KEY (club_id)      REFERENCES clubs(club_id),
    CONSTRAINT fk_ge_player    FOREIGN KEY (player_id)    REFERENCES players(player_id),
    CONSTRAINT fk_ge_player_in FOREIGN KEY (player_in_id) REFERENCES players(player_id)
);

-- ── player_valuations ─────────────────────────────────────────────────────────
CREATE TABLE player_valuations (
    player_id             INT    NOT NULL,
    date                  DATE   NOT NULL,
    market_value_in_eur   BIGINT,
    current_club_id       INT,
    CONSTRAINT pk_player_valuations PRIMARY KEY (player_id, date),
    CONSTRAINT fk_pv_player FOREIGN KEY (player_id)      REFERENCES players(player_id),
    CONSTRAINT fk_pv_club   FOREIGN KEY (current_club_id) REFERENCES clubs(club_id)
);

-- ── transfers ─────────────────────────────────────────────────────────────────
CREATE TABLE transfers (
    transfer_id           INT          NOT NULL IDENTITY(1,1),
    player_id             INT          NOT NULL,
    transfer_date         DATE,
    season                INT,
    from_club_id          INT,
    to_club_id            INT,
    from_club_name        VARCHAR(100),
    to_club_name          VARCHAR(100),
    transfer_fee          BIGINT,
    market_value_in_eur   BIGINT,
    CONSTRAINT pk_transfers  PRIMARY KEY (transfer_id),
    CONSTRAINT fk_tr_player  FOREIGN KEY (player_id)   REFERENCES players(player_id),
    CONSTRAINT fk_tr_from    FOREIGN KEY (from_club_id) REFERENCES clubs(club_id),
    CONSTRAINT fk_tr_to      FOREIGN KEY (to_club_id)   REFERENCES clubs(club_id)
);
