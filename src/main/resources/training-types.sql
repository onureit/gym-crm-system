INSERT INTO gym_crm.training_type (name)
SELECT 'YOGA' WHERE NOT EXISTS (SELECT 1 FROM gym_crm.training_type WHERE name = 'YOGA');

INSERT INTO gym_crm.training_type (name)
SELECT 'LIFTING' WHERE NOT EXISTS (SELECT 1 FROM gym_crm.training_type WHERE name = 'LIFTING');

INSERT INTO gym_crm.training_type (name)
SELECT 'AEROBICA' WHERE NOT EXISTS (SELECT 1 FROM gym_crm.training_type WHERE name = 'AEROBICA');
