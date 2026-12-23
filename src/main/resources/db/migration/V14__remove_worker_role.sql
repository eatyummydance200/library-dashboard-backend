-- 근로학생(worker) 계정을 없앤다. 행은 기록(FK) 때문에 남기고 보기 전용으로 바꿔 잠근다.
-- active=false와 version+1로 기존 세션도 끊긴다.
UPDATE users SET active = FALSE, version = version + 1, role = 'VIEWER' WHERE role = 'WORKER';
ALTER TABLE users DROP CONSTRAINT users_role_check;
ALTER TABLE users ADD CONSTRAINT users_role_check CHECK (role IN ('ADMIN','VIEWER'));
