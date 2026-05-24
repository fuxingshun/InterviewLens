CREATE TABLE IF NOT EXISTS users (
    id VARCHAR(36) PRIMARY KEY,
    username VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255),
    display_name VARCHAR(100),
    role VARCHAR(50),
    status VARCHAR(50),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS model_configs (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36),
    provider_type VARCHAR(50),
    base_url VARCHAR(500),
    api_key_cipher TEXT,
    model_name VARCHAR(100),
    temperature DECIMAL(4,2),
    max_tokens INT,
    streaming_enabled BOOLEAN,
    is_default BOOLEAN,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    INDEX idx_model_configs_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS interview_tasks (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36),
    task_name VARCHAR(200) NOT NULL,
    target_role VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    progress INT NOT NULL DEFAULT 0,
    error_message TEXT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    INDEX idx_interview_tasks_user_id (user_id),
    INDEX idx_interview_tasks_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS material_files (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    file_type VARCHAR(50) NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    storage_path VARCHAR(1000) NOT NULL,
    content_type VARCHAR(255),
    file_size BIGINT NOT NULL,
    checksum VARCHAR(128) NOT NULL,
    parse_status VARCHAR(50) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_material_files_task_id (task_id),
    INDEX idx_material_files_parse_status (parse_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS resume_profiles (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    material_file_id VARCHAR(36) NOT NULL,
    raw_text LONGTEXT NOT NULL,
    structured_json JSON,
    corrected_json JSON,
    tech_keywords JSON,
    project_keywords JSON,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    INDEX idx_resume_profiles_task_id (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS jd_profiles (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    material_file_id VARCHAR(36),
    raw_text LONGTEXT,
    structured_json JSON,
    match_summary TEXT,
    match_score INT,
    gap_items_json JSON,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_jd_profiles_task_id (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS source_packages (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    material_file_id VARCHAR(36) NOT NULL,
    project_name VARCHAR(255),
    included_file_count INT NOT NULL DEFAULT 0,
    skipped_file_count INT NOT NULL DEFAULT 0,
    tech_stack_json JSON,
    directory_summary_json JSON,
    module_summary_json JSON,
    risk_summary_json JSON,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_source_packages_task_id (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS knowledge_chunks (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36),
    source_type VARCHAR(50) NOT NULL,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    metadata_json JSON,
    embedding LONGTEXT,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_knowledge_chunks_task_id (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS interview_questions (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    title VARCHAR(255),
    question_text TEXT NOT NULL,
    question_type VARCHAR(50) NOT NULL,
    difficulty VARCHAR(50),
    source_basis VARCHAR(50),
    competency_points_json JSON,
    follow_up_directions_json JSON,
    priority VARCHAR(50),
    status VARCHAR(50),
    source_order INT,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_interview_questions_task_id (task_id),
    INDEX idx_interview_questions_question_type (question_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS reference_answers (
    id VARCHAR(36) PRIMARY KEY,
    question_id VARCHAR(36) NOT NULL,
    answer_type VARCHAR(50),
    direct_answer TEXT,
    detail_answer LONGTEXT,
    project_relation TEXT,
    caveats TEXT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    INDEX idx_reference_answers_question_id (question_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS mock_sessions (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(36),
    status VARCHAR(50) NOT NULL,
    current_question_id VARCHAR(36),
    started_at DATETIME(6) NOT NULL,
    ended_at DATETIME(6),
    INDEX idx_mock_sessions_task_id (task_id),
    INDEX idx_mock_sessions_user_id (user_id),
    INDEX idx_mock_sessions_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS answer_records (
    id VARCHAR(36) PRIMARY KEY,
    session_id VARCHAR(36) NOT NULL,
    question_id VARCHAR(36),
    question_text TEXT,
    user_answer LONGTEXT,
    ai_follow_up TEXT,
    score_total INT,
    score_json JSON,
    improvement_advice TEXT,
    better_answer LONGTEXT,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_answer_records_session_id (session_id),
    INDEX idx_answer_records_question_id (question_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS interview_reports (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    session_id VARCHAR(36),
    overall_score INT,
    dimension_scores_json JSON,
    high_risk_questions_json JSON,
    weakness_summary TEXT,
    review_plan TEXT,
    report_markdown LONGTEXT,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_interview_reports_task_id (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
