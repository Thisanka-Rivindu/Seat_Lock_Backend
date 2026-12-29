CREATE TABLE events (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    organizer_id     BIGINT        NOT NULL,
    title            VARCHAR(150)  NOT NULL,
    description      VARCHAR(5000) NOT NULL,
    venue            VARCHAR(200)  NOT NULL,
    starts_at        DATETIME(6)   NOT NULL,
    image_filename   VARCHAR(50)   NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    rejection_reason VARCHAR(500),
    version          BIGINT        NOT NULL,
    created_at       DATETIME(6)   NOT NULL,
    updated_at       DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_events_organizer FOREIGN KEY (organizer_id) REFERENCES users (id)
);

CREATE TABLE sections (
    id            BIGINT         NOT NULL AUTO_INCREMENT,
    event_id      BIGINT         NOT NULL,
    name          VARCHAR(50)    COLLATE utf8mb4_bin NOT NULL,
    row_count     INT            NOT NULL,
    seats_per_row INT            NOT NULL,
    price         DECIMAL(10, 2) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_sections_event_name UNIQUE (event_id, name),
    CONSTRAINT fk_sections_event FOREIGN KEY (event_id) REFERENCES events (id)
);

CREATE TABLE seats (
    id         BIGINT NOT NULL AUTO_INCREMENT,
    section_id BIGINT NOT NULL,
    row_no     INT    NOT NULL,
    seat_no    INT    NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_seats_section_row_seat UNIQUE (section_id, row_no, seat_no),
    CONSTRAINT fk_seats_section FOREIGN KEY (section_id) REFERENCES sections (id)
);
