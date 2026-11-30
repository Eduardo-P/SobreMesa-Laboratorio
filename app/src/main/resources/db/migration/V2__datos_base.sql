-- Usuario administrador inicial (contrasena de demostracion Admin.2026, cifrada con BCrypt).
-- Debe cambiarse en una instalacion real.
insert into usuario (username, password_hash, nombre, rol)
values ('admin', '$2a$10$heBq9YNXFHjuvHR7ldoHv.ajT.u66CdYVEpXqjfz9jI8ox6QNFONu', 'Administrador', 'ADMIN');
