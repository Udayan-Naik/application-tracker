-- Fixed list of skills the profile may use. The tag is what is stored and sent to freehire;
-- the label is what the user sees in the dropdown.
CREATE TABLE skill_catalog (
    tag      VARCHAR(64) PRIMARY KEY,
    label    VARCHAR(100) NOT NULL,
    category VARCHAR(32)  NOT NULL,
    sort_order INTEGER    NOT NULL DEFAULT 0
);

INSERT INTO skill_catalog (tag, label, category, sort_order) VALUES
    ('java',                 'Java',                 'language',  10),
    ('javascript',           'JavaScript',           'language',  20),
    ('typescript',           'TypeScript',           'language',  30),
    ('spring',               'Spring',               'framework', 40),
    ('angular',              'Angular',              'framework', 50),
    ('maven',                'Maven',                'tool',      60),
    ('git',                  'Git',                  'tool',      70),
    ('version-control',      'Version control',      'tool',      80),
    ('linux',                'Linux',                'tool',      90),
    ('docker',               'Docker',               'cloud',    100),
    ('kubernetes',           'Kubernetes',           'cloud',    110),
    ('cloud',                'Cloud',                'cloud',    120),
    ('devops',               'DevOps',               'cloud',    130),
    ('ci-cd',                'CI/CD',                'cloud',    140),
    ('api',                  'API',                  'design',   150),
    ('rest',                 'REST',                 'design',   160),
    ('microservices',        'Microservices',        'design',   170),
    ('distributed-systems',  'Distributed systems',  'design',   180),
    ('design-patterns',      'Design patterns',      'design',   190),
    ('oop',                  'OOP',                  'design',   200),
    ('oauth',                'OAuth',                'security', 210),
    ('postgresql',           'PostgreSQL',           'data',     220),
    ('mysql',                'MySQL',                'data',     230),
    ('rdbms',                'RDBMS',                'data',     240),
    ('nosql',                'NoSQL',                'data',     250),
    ('redis',                'Redis',                'data',     260),
    ('change-management',    'Change management',    'process',  270),
    ('claude-code',          'Claude Code',          'ai',       280);
