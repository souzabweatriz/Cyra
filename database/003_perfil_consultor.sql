ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS data_nascimento date;
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS cpf varchar(11);
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS foto_perfil text;
CREATE UNIQUE INDEX IF NOT EXISTS uk_usuarios_cpf ON usuarios(cpf) WHERE cpf IS NOT NULL;
