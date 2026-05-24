DROP TABLE IF EXISTS interview_reports;
DROP TABLE IF EXISTS answer_records;
DROP TABLE IF EXISTS mock_sessions;
DROP TABLE IF EXISTS reference_answers;
DROP TABLE IF EXISTS interview_questions;
DROP TABLE IF EXISTS knowledge_chunks;
DROP TABLE IF EXISTS source_packages;
DROP TABLE IF EXISTS jd_profiles;
DROP TABLE IF EXISTS resume_profiles;
DROP TABLE IF EXISTS material_files;
DROP TABLE IF EXISTS interview_tasks;
DROP TABLE IF EXISTS model_configs;
DROP TABLE IF EXISTS users;

CREATE TABLE users (
    id VARCHAR(36) PRIMARY KEY,
    username VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255),
    display_name VARCHAR(100),
    role VARCHAR(50),
    status VARCHAR(50),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE model_configs (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36),
    provider_type VARCHAR(50),
    base_url VARCHAR(500),
    api_key_cipher CLOB,
    model_name VARCHAR(100),
    temperature DECIMAL(4,2),
    max_tokens INT,
    streaming_enabled BOOLEAN,
    is_default BOOLEAN,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE interview_tasks (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36),
    task_name VARCHAR(200) NOT NULL,
    target_role VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    progress INT NOT NULL,
    error_message CLOB,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE material_files (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    file_type VARCHAR(50) NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    storage_path VARCHAR(1000) NOT NULL,
    content_type VARCHAR(255),
    file_size BIGINT NOT NULL,
    checksum VARCHAR(128) NOT NULL,
    parse_status VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE resume_profiles (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    material_file_id VARCHAR(36) NOT NULL,
    raw_text CLOB NOT NULL,
    structured_json CLOB,
    corrected_json CLOB,
    tech_keywords CLOB,
    project_keywords CLOB,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE jd_profiles (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    material_file_id VARCHAR(36),
    raw_text CLOB,
    structured_json CLOB,
    match_summary CLOB,
    match_score INT,
    gap_items_json CLOB,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE source_packages (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    material_file_id VARCHAR(36) NOT NULL,
    project_name VARCHAR(255),
    included_file_count INT NOT NULL,
    skipped_file_count INT NOT NULL,
    tech_stack_json CLOB,
    directory_summary_json CLOB,
    module_summary_json CLOB,
    risk_summary_json CLOB,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE knowledge_chunks (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36),
    source_type VARCHAR(50) NOT NULL,
    title VARCHAR(255) NOT NULL,
    content CLOB NOT NULL,
    metadata_json CLOB,
    embedding CLOB,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE interview_questions (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    title VARCHAR(255),
    question_text CLOB NOT NULL,
    question_type VARCHAR(50) NOT NULL,
    difficulty VARCHAR(50),
    source_basis VARCHAR(50),
    competency_points_json CLOB,
    follow_up_directions_json CLOB,
    priority VARCHAR(50),
    status VARCHAR(50),
    source_order INT,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE reference_answers (
    id VARCHAR(36) PRIMARY KEY,
    question_id VARCHAR(36) NOT NULL,
    answer_type VARCHAR(50),
    direct_answer CLOB,
    detail_answer CLOB,
    project_relation CLOB,
    caveats CLOB,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE mock_sessions (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(36),
    status VARCHAR(50) NOT NULL,
    current_question_id VARCHAR(36),
    started_at TIMESTAMP NOT NULL,
    ended_at TIMESTAMP
);

CREATE TABLE answer_records (
    id VARCHAR(36) PRIMARY KEY,
    session_id VARCHAR(36) NOT NULL,
    question_id VARCHAR(36),
    question_text CLOB,
    user_answer CLOB,
    ai_follow_up CLOB,
    score_total INT,
    score_json CLOB,
    improvement_advice CLOB,
    better_answer CLOB,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE interview_reports (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    session_id VARCHAR(36),
    overall_score INT,
    dimension_scores_json CLOB,
    high_risk_questions_json CLOB,
    weakness_summary CLOB,
    review_plan CLOB,
    report_markdown CLOB,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX idx_interview_tasks_user_id ON interview_tasks(user_id);
CREATE INDEX idx_interview_tasks_status ON interview_tasks(status);
CREATE INDEX idx_material_files_task_id ON material_files(task_id);
CREATE INDEX idx_material_files_parse_status ON material_files(parse_status);
CREATE INDEX idx_resume_profiles_task_id ON resume_profiles(task_id);
CREATE INDEX idx_jd_profiles_task_id ON jd_profiles(task_id);
CREATE INDEX idx_source_packages_task_id ON source_packages(task_id);
CREATE INDEX idx_knowledge_chunks_task_id ON knowledge_chunks(task_id);
CREATE INDEX idx_interview_questions_task_id ON interview_questions(task_id);
CREATE INDEX idx_interview_questions_question_type ON interview_questions(question_type);
CREATE INDEX idx_reference_answers_question_id ON reference_answers(question_id);
CREATE INDEX idx_mock_sessions_task_id ON mock_sessions(task_id);
CREATE INDEX idx_mock_sessions_user_id ON mock_sessions(user_id);
CREATE INDEX idx_mock_sessions_status ON mock_sessions(status);
CREATE INDEX idx_answer_records_session_id ON answer_records(session_id);
CREATE INDEX idx_answer_records_question_id ON answer_records(question_id);
CREATE INDEX idx_interview_reports_task_id ON interview_reports(task_id);
