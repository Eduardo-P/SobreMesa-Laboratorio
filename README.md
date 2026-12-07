# SobreMesa

Aplicación web para dividir y pagar la cuenta de un restaurante por comensal. El mozo carga el pedido y pide la cuenta; cada comensal entra desde su celular con el QR de la mesa, su alias y un PIN, marca lo que consumió (o elige partes iguales) y paga su parte por una pasarela simulada o en efectivo que confirma el mozo. El cajero cierra la cuenta y el turno y obtiene un reporte consolidado.

Proyecto del curso Calidad de Software. Integrantes: Eduardo Portugal y Hernan Choquehuanca. Versión 1.1.1 (1.0.0 + CC-03: cobro en unidades de S/ 0,10 + corrección de DEF-03 en la carga de datos).

## 1. Requisitos

| Componente | Versión usada | Nota |
|---|---|---|
| JDK | 21 (Eclipse Temurin 21.0.13) | `java -version` |
| Maven | 3.9.16 | `mvn -v` |
| PostgreSQL | 18 | Instalado o en Docker (`docker-compose.yml`) |
| Docker Desktop | opcional | Para la base de datos en contenedor |
| Google Chrome | opcional | Solo para las pruebas Selenium; si no está, Selenium Manager descarga Chrome for Testing |
| Apache JMeter | 5.6.3 | Solo para las pruebas de rendimiento |

## 2. Instalación

1. Base de datos. Con Docker:
   ```
   docker compose up -d
   ```
   Crea PostgreSQL 18 en `localhost:5432` con el usuario `sobremesa` y las bases `sobremesa`, `sobremesa_test` y `sobremesa_perf`.
   Con PostgreSQL instalado: crear el usuario `sobremesa` y las tres bases.
2. Contraseña de la base: variable de entorno `SOBREMESA_DB_PASSWORD` (por defecto `sobremesa_dev`, solo para desarrollo).
3. Compilar:
   ```
   cd app
   mvn clean package
   ```

## 3. Configuración

`app/src/main/resources/application.properties`:

| Propiedad | Valor por defecto | Uso |
|---|---|---|
| `server.port` | 8080 | Puerto |
| `sobremesa.url-base` | `http://localhost:8080` | Dirección que se codifica en los QR. Para usar celulares en la misma wifi, poner la IP del equipo, por ejemplo `http://192.168.1.20:8080` |
| `sobremesa.propinas-permitidas` | 0,5,10 | Porcentajes de propina (RN-05) |
| `sobremesa.minutos-inactividad` | 10 | Alerta de cuenta inactiva (RN-11) |
| `sobremesa.intentos-pin` / `minutos-bloqueo-pin` | 5 / 5 | Bloqueo por PIN incorrecto (RN-08) |
| `sobremesa.partes-minimas` / `partes-maximas` | 2 / 20 | Partes iguales (RN-03) |
| `sobremesa.latencia-pasarela-ms` | 200 | Latencia de la pasarela simulada |

Perfiles: `test` (base `sobremesa_test`, puerto 8081, usado por Selenium) y `perf` (base `sobremesa_perf`, registro mínimo, usado por JMeter).

## 4. Ejecución

```
cd app
java -jar target/sobremesa-1.1.1.jar          # o: mvn spring-boot:run
```

Al arrancar, Flyway crea el esquema (migraciones `V1`, `V2`, `V3`). Luego cargar los datos de demostración:

```
powershell -ExecutionPolicy Bypass -File scripts\cargar-datos.ps1 demo
```

Abrir `http://localhost:8080`.

### Credenciales de demostración (solo datos de prueba)

| Usuario | Contraseña | Rol |
|---|---|---|
| admin | Admin.2026 | Administrador |
| cajero | Cajero.2026 | Cajero |
| mozo | Mozo.2026 | Mozo |
| mozo2 | Mozo.2026 | Mozo |

El comensal no tiene usuario: entra con el enlace del QR de la mesa (pantalla Mesas y QR del administrador), un alias y el PIN que muestra el pedido de la mesa al pedir la cuenta. Para simular un pago rechazado, escribir `000000` como código en la pasarela simulada.

## 5. Pruebas

| Prueba | Comando | Reporte |
|---|---|---|
| Unitarias y cobertura | `mvn test` | `target/surefire-reports`, `target/site/jacoco/index.html` |
| Unitarias con umbral de 80 % en `dominio.reglas` | `mvn verify` | Falla si no se alcanza |
| Selenium (aceptación y regresión web) | `mvn verify -Pe2e` | `target/failsafe-reports`, capturas en `target/e2e-capturas` |
| Selenium con navegador visible | `mvn verify -Pe2e -Dnavegador.visible=true` | — |
| Rendimiento (JMeter, modo no gráfico) | `pruebas/jmeter/ronda.sh <carpeta>` con la aplicación en el perfil `perf` | `.jtl` y reporte HTML por escenario |

Las pruebas Selenium levantan la aplicación en el puerto 8081 con la base `sobremesa_test`, que se limpia al iniciar.

## 6. Respaldo y restauración

```
powershell -ExecutionPolicy Bypass -File scripts\respaldo.ps1
powershell -ExecutionPolicy Bypass -File scripts\restaurar.ps1 -Archivo respaldos\sobremesa_AAAAMMDD_HHMMSS.dump
```

## 7. Estructura

```
app/                  producto (Maven): código, migraciones, pruebas unitarias y Selenium
  src/main/java/pe/sobremesa/
    dominio/reglas/   reglas de negocio en Java puro (CalculadoraDivision, ControlSaldo, PoliticaCuenta, PoliticaTurno, Dinero)
    dominio/modelo/   entidades JPA y estados
    aplicacion/       servicios transaccionales de los procesos P1 a P5
    infraestructura/  persistencia, seguridad, pasarela simulada, QR, configuración
    web/              controladores del personal y del comensal
  db/datos/demo.sql   datos de demostración
pruebas/jmeter/       plan JMeter, datos de carga y scripts
scripts/              respaldo, restauración y carga de datos
```

## 8. Servicio externo simulado y componentes de terceros

- La pasarela de pago es simulada (`PasarelaSimulada`): no mueve dinero; aprueba siempre salvo el código `000000`. Está detrás de la interfaz `PasarelaPago`.
- Componentes de terceros y licencias: Spring Boot, Spring Framework y Spring Security (Apache 2.0), Hibernate ORM (Apache 2.0), Thymeleaf (Apache 2.0), Flyway Community (Apache 2.0), controlador JDBC de PostgreSQL (BSD-2), ZXing (Apache 2.0), JUnit (EPL 2.0), AssertJ (Apache 2.0), Mockito (MIT), JaCoCo (EPL 2.0), Selenium (Apache 2.0), Apache JMeter (Apache 2.0), PostgreSQL (PostgreSQL License).

## 9. Limitaciones

- Sin comprobantes electrónicos: la constancia es un documento interno.
- La actualización en vivo es por sondeo cada 3 s; no hay WebSocket.
- Pensado para un solo local y una sola instancia de la aplicación.
