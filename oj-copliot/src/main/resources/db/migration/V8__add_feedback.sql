CREATE TABLE IF NOT EXISTS feedback (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    content TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reply TEXT,
    create_time DATETIME NOT NULL,
    reply_time DATETIME,
    visibility VARCHAR(20) NOT NULL DEFAULT 'PUBLIC'
);
