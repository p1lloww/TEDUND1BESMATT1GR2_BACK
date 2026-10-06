-- Módulo spaces (Espaços): espaços acadêmicos, laboratórios de informática e softwares instalados.
-- GES-05 · RNF026 · D07 · D16 · D18 · D21.
-- academic_center_id é só o id do CA (módulo academic), sem FK (D16).
-- Disponibilidade por período NÃO fica aqui: é calculada em requests (D01, RN020).

CREATE TABLE spaces_space (
                              id                  uuid         NOT NULL,
                              academic_center_id  uuid         NOT NULL,                   -- RN013
                              acronym             varchar(20)  NOT NULL,
                              name                varchar(150) NOT NULL,
                              space_type          varchar(20)  NOT NULL,                   -- RN011
                              description         varchar(500),
                              capacity            integer      NOT NULL,
                              location            varchar(150) NOT NULL,
                              registered_at       date         NOT NULL,
                              status              varchar(10)  NOT NULL,
                              inactivation_reason varchar(300),                            -- RF029
                              CONSTRAINT pk_spaces_space PRIMARY KEY (id),
                              CONSTRAINT uq_spaces_space_acronym UNIQUE (academic_center_id, acronym),
    -- Permite a FK composta de spaces_computer_lab, que garante que só laboratório tem dados de laboratório.
                              CONSTRAINT uq_spaces_space_id_type UNIQUE (id, space_type),
                              CONSTRAINT ck_spaces_space_type CHECK (space_type IN ('LABORATORY', 'ROOM', 'AUDITORIUM')),
                              CONSTRAINT ck_spaces_space_capacity CHECK (capacity > 0),
                              CONSTRAINT ck_spaces_space_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
                              CONSTRAINT ck_spaces_space_inactivation_reason
                                  CHECK (status = 'ACTIVE' OR (inactivation_reason IS NOT NULL AND length(btrim(inactivation_reason)) > 0))
);
CREATE INDEX ix_spaces_space_academic_center_id ON spaces_space (academic_center_id);

-- Tipos de computador: lista configurável (Documento de Requisitos, Seção 6, item 6).
CREATE TABLE spaces_computer_type (
                                      id     uuid         NOT NULL,
                                      name   varchar(100) NOT NULL,
                                      status varchar(10)  NOT NULL,
                                      CONSTRAINT pk_spaces_computer_type PRIMARY KEY (id),
                                      CONSTRAINT uq_spaces_computer_type_name UNIQUE (name),
                                      CONSTRAINT ck_spaces_computer_type_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

-- Dados próprios do laboratório de informática (RN014, RF026).
CREATE TABLE spaces_computer_lab (
                                     space_id         uuid        NOT NULL,
                                     space_type       varchar(20) NOT NULL DEFAULT 'LABORATORY',
                                     computer_type_id uuid        NOT NULL,
                                     CONSTRAINT pk_spaces_computer_lab PRIMARY KEY (space_id),
                                     CONSTRAINT fk_spaces_computer_lab_space FOREIGN KEY (space_id, space_type) REFERENCES spaces_space (id, space_type),
                                     CONSTRAINT fk_spaces_computer_lab_computer_type FOREIGN KEY (computer_type_id) REFERENCES spaces_computer_type (id),
                                     CONSTRAINT ck_spaces_computer_lab_type CHECK (space_type = 'LABORATORY')
);

-- Software instalado no laboratório (RF027, RF036).
CREATE TABLE spaces_installed_software (
                                           id              uuid         NOT NULL,
                                           computer_lab_id uuid         NOT NULL,
                                           name            varchar(150) NOT NULL,
                                           download_url    varchar(500) NOT NULL,
                                           license_type    varchar(20)  NOT NULL,                       -- RN014
                                           purpose         varchar(500) NOT NULL,
                                           installed_at    timestamptz  NOT NULL,
                                           CONSTRAINT pk_spaces_installed_software PRIMARY KEY (id),
                                           CONSTRAINT fk_spaces_installed_software_computer_lab FOREIGN KEY (computer_lab_id) REFERENCES spaces_computer_lab (space_id),
                                           CONSTRAINT ck_spaces_installed_software_license CHECK (license_type IN ('PROPRIETARY', 'FREE'))
);
CREATE INDEX ix_spaces_installed_software_computer_lab_id ON spaces_installed_software (computer_lab_id);

-- Disciplinas que usam o software (RF027).
CREATE TABLE spaces_installed_software_subject (
                                                   software_id  uuid         NOT NULL,
                                                   subject_name varchar(150) NOT NULL,
                                                   CONSTRAINT pk_spaces_installed_software_subject PRIMARY KEY (software_id, subject_name),
                                                   CONSTRAINT fk_spaces_installed_software_subject_software FOREIGN KEY (software_id) REFERENCES spaces_installed_software (id)
);