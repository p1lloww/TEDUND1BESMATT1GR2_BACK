-- Módulo spaces: valores iniciais da lista configurável de tipos de computador (ESP-02, RF026, D04).
-- Documento de Requisitos, Seção 6, item 6: tipo de computador como lista configurável. O administrador
-- pode cadastrar outros e inativar estes pela API (/computer-types). Ids fixos para o seed ser reproduzível (D21).

INSERT INTO spaces_computer_type (id, name, status) VALUES
    ('3f6b2c10-5d1a-4e8b-9c2f-7a4e1b0c0001', 'Desktop', 'ACTIVE'),
    ('3f6b2c10-5d1a-4e8b-9c2f-7a4e1b0c0002', 'All-in-one', 'ACTIVE'),
    ('3f6b2c10-5d1a-4e8b-9c2f-7a4e1b0c0003', 'Notebook', 'ACTIVE'),
    ('3f6b2c10-5d1a-4e8b-9c2f-7a4e1b0c0004', 'Workstation', 'ACTIVE'),
    ('3f6b2c10-5d1a-4e8b-9c2f-7a4e1b0c0005', 'Thin client', 'ACTIVE');
