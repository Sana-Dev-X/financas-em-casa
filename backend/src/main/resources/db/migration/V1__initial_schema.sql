CREATE TABLE users (
    id uuid NOT NULL PRIMARY KEY,
    created_at timestamp(6) with time zone NOT NULL,
    email varchar(255) NOT NULL,
    enabled boolean NOT NULL,
    name varchar(120) NOT NULL,
    password_hash varchar(255) NOT NULL,
    role varchar(10) NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE income_series (
    id uuid NOT NULL PRIMARY KEY,
    amount numeric(19, 2) NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    day_of_month integer NOT NULL,
    description varchar(120) NOT NULL,
    start_date date NOT NULL,
    type varchar(10) NOT NULL,
    owner_id uuid NOT NULL,
    CONSTRAINT fk_income_series_owner FOREIGN KEY (owner_id) REFERENCES users (id)
);

CREATE TABLE bills (
    id uuid NOT NULL PRIMARY KEY,
    amount numeric(19, 2) NOT NULL,
    category varchar(20) NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    description varchar(500),
    first_due_date date NOT NULL,
    name varchar(120) NOT NULL,
    recurrence varchar(20) NOT NULL,
    total_installments integer,
    owner_id uuid NOT NULL,
    approval_status varchar(20),
    portal_link varchar(500),
    responded_at timestamp(6) with time zone,
    created_by_id uuid,
    transfer_requested_at timestamp(6) with time zone,
    transfer_responded_at timestamp(6) with time zone,
    transfer_status varchar(20),
    transfer_recipient_id uuid,
    transfer_requested_by_id uuid,
    CONSTRAINT fk_bills_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT fk_bills_created_by FOREIGN KEY (created_by_id) REFERENCES users (id),
    CONSTRAINT fk_bills_transfer_recipient FOREIGN KEY (transfer_recipient_id) REFERENCES users (id),
    CONSTRAINT fk_bills_transfer_requester FOREIGN KEY (transfer_requested_by_id) REFERENCES users (id)
);

CREATE TABLE installments (
    id uuid NOT NULL PRIMARY KEY,
    amount numeric(19, 2) NOT NULL,
    due_date date NOT NULL,
    number integer NOT NULL,
    paid_at timestamp(6) with time zone,
    status varchar(10) NOT NULL,
    bill_id uuid NOT NULL,
    CONSTRAINT uk_installments_bill_number UNIQUE (bill_id, number),
    CONSTRAINT fk_installments_bill FOREIGN KEY (bill_id) REFERENCES bills (id)
);

CREATE TABLE incomes (
    id uuid NOT NULL PRIMARY KEY,
    amount numeric(19, 2) NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    description varchar(120) NOT NULL,
    receipt_date date NOT NULL,
    received_at timestamp(6) with time zone,
    recurrence varchar(10) NOT NULL,
    type varchar(10) NOT NULL,
    owner_id uuid NOT NULL,
    excluded boolean,
    series_id uuid,
    CONSTRAINT fk_incomes_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT fk_incomes_series FOREIGN KEY (series_id) REFERENCES income_series (id)
);

CREATE TABLE financial_audit_logs (
    id uuid NOT NULL PRIMARY KEY,
    action varchar(30) NOT NULL,
    actor_id uuid NOT NULL,
    actor_name varchar(120) NOT NULL,
    current_values ${longTextType},
    entity_id uuid NOT NULL,
    entity_type varchar(10) NOT NULL,
    occurred_at timestamp(6) with time zone NOT NULL,
    previous_values ${longTextType},
    summary varchar(500) NOT NULL
);
