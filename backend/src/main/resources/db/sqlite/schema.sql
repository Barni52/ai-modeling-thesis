CREATE TABLE IF NOT EXISTS chat_memory (
  workspace_id   TEXT PRIMARY KEY,
  messages_json  TEXT NOT NULL,
  updated_at     INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS plan_doc (
  workspace_id   TEXT PRIMARY KEY,
  content        TEXT NOT NULL,
  updated_at     INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS pdf_attachment (
  id                INTEGER PRIMARY KEY AUTOINCREMENT,
  workspace_id      TEXT NOT NULL,
  user_msg_ordinal  INTEGER NOT NULL,
  filename          TEXT NOT NULL,
  content_type      TEXT NOT NULL,
  size_bytes        INTEGER NOT NULL,
  data              BLOB NOT NULL,
  created_at        INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_pdf_attachment_lookup
  ON pdf_attachment(workspace_id, user_msg_ordinal);

CREATE TABLE IF NOT EXISTS ai_turn (
  id             TEXT PRIMARY KEY,
  workspace_id   TEXT NOT NULL,
  prompt_snippet TEXT,
  started_at     INTEGER NOT NULL,
  status         TEXT NOT NULL,
  acknowledged   INTEGER NOT NULL DEFAULT 0,
  barrier_reason TEXT
);

CREATE INDEX IF NOT EXISTS idx_ai_turn_ws ON ai_turn(workspace_id, started_at);

CREATE TABLE IF NOT EXISTS ai_change (
  turn_id      TEXT NOT NULL,
  seq          INTEGER NOT NULL,
  tool         TEXT NOT NULL,
  file_path    TEXT,
  summary_json TEXT,
  status       TEXT NOT NULL,
  PRIMARY KEY (turn_id, seq)
);

CREATE TABLE IF NOT EXISTS ai_snapshot (
  turn_id      TEXT NOT NULL,
  file_path    TEXT NOT NULL,
  kind         TEXT NOT NULL,
  domain       TEXT NOT NULL,
  payload_json TEXT NOT NULL,
  PRIMARY KEY (turn_id, file_path, kind, domain)
);
