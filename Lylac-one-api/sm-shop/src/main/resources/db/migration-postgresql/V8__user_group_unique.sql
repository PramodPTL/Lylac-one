-- A user belongs to each group once (plan module 10c).
--
-- USER_GROUP had no primary key, and saving an admin user loaded through UserRepository.findByUserName
-- wrote each of its groups once per permission in that group. This removes the extra copies, keeping
-- one row for each user and group, then adds the primary key so a copy can never be written again.

DELETE FROM salesmanager.user_group a
    USING salesmanager.user_group b
    WHERE a.ctid < b.ctid
      AND a.user_id = b.user_id
      AND a.group_id = b.group_id;

ALTER TABLE salesmanager.user_group
    ADD CONSTRAINT user_group_pkey PRIMARY KEY (user_id, group_id);
