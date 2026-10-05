-- Módulo requests (Solicitações): reservas de espaço e solicitações de software.
-- GES-05 · RNF026 · D01 · D11 · D16 · D21.
-- space_id, computer_lab_id e as colunas *_professor_id / *_center_id são só ids de outros módulos, sem FK (D16);
-- a existência é validada pelo service, pelas APIs públicas de spaces e academic.

CREATE TABLE requests_reservation (
                                      id                       uuid         NOT NULL,
                                      space_id                 uuid         NOT NULL,              -- RN016: um espaço por solicitação
                                      requester_professor_id   uuid         NOT NULL,              -- RF039
                                      requester_center_id      uuid         NOT NULL,
                                      request_date             date         NOT NULL,
                                      usage_date               date         NOT NULL,
                                      start_time               time         NOT NULL,
                                      end_time                 time         NOT NULL,
                                      status                   varchar(10)  NOT NULL,              -- ciclo da D11
                                      justification            varchar(500),                       -- obrigatória na reprovação (RN021)
                                      reviewed_by_professor_id uuid,
                                      reviewed_at              timestamptz,
                                      released_at              timestamptz,                        -- confirmação de liberação (RF043)
                                      CONSTRAINT pk_requests_reservation PRIMARY KEY (id),
                                      CONSTRAINT ck_requests_reservation_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELED', 'FINISHED')),
                                      CONSTRAINT ck_requests_reservation_time_range CHECK (end_time > start_time),            -- RN017
                                      CONSTRAINT ck_requests_reservation_usage_date CHECK (usage_date >= request_date),       -- RN017
                                      CONSTRAINT ck_requests_reservation_justification
                                          CHECK (status <> 'REJECTED' OR (justification IS NOT NULL AND length(btrim(justification)) > 0)),
                                      CONSTRAINT ck_requests_reservation_released CHECK ((status = 'FINISHED') = (released_at IS NOT NULL))
);
-- Apoia a verificação de conflito de horário (RN019) e a consulta de períodos reservados (RF038).
CREATE INDEX ix_requests_reservation_space_date ON requests_reservation (space_id, usage_date);
CREATE INDEX ix_requests_reservation_requester ON requests_reservation (requester_professor_id);

CREATE TABLE requests_software_request (
                                           id                       uuid         NOT NULL,
                                           computer_lab_id          uuid         NOT NULL,              -- RN025
                                           requester_professor_id   uuid         NOT NULL,
                                           requester_center_id      uuid         NOT NULL,
                                           request_date             date         NOT NULL,
                                           status                   varchar(10)  NOT NULL,
                                           justification            varchar(500),
                                           reviewed_by_professor_id uuid,
                                           reviewed_at              timestamptz,
                                           installed_at             timestamptz,                        -- conclusão da instalação (RF036)
                                           CONSTRAINT pk_requests_software_request PRIMARY KEY (id),
                                           CONSTRAINT ck_requests_software_request_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELED', 'INSTALLED')),
                                           CONSTRAINT ck_requests_software_request_justification
                                               CHECK (status <> 'REJECTED' OR (justification IS NOT NULL AND length(btrim(justification)) > 0)),
                                           CONSTRAINT ck_requests_software_request_installed CHECK ((status = 'INSTALLED') = (installed_at IS NOT NULL))
);
CREATE INDEX ix_requests_software_request_computer_lab_id ON requests_software_request (computer_lab_id);
CREATE INDEX ix_requests_software_request_requester ON requests_software_request (requester_professor_id);

-- Softwares pedidos (RF044): uma solicitação pode ter vários.
CREATE TABLE requests_software_request_item (
                                                id                  uuid         NOT NULL,
                                                software_request_id uuid         NOT NULL,
                                                software_name       varchar(150) NOT NULL,
                                                download_url        varchar(500) NOT NULL,
                                                license_type        varchar(20)  NOT NULL,
                                                purpose             varchar(500) NOT NULL,
                                                CONSTRAINT pk_requests_software_request_item PRIMARY KEY (id),
                                                CONSTRAINT fk_requests_software_request_item_request FOREIGN KEY (software_request_id) REFERENCES requests_software_request (id),
                                                CONSTRAINT ck_requests_software_request_item_license CHECK (license_type IN ('PROPRIETARY', 'FREE'))
);
CREATE INDEX ix_requests_software_request_item_request_id ON requests_software_request_item (software_request_id);