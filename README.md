# Kata 5 — Balanceo de carga dinámico con NGINX y Consul

## 1. Objetivo de la entrega
Implementar un sistema de microservicios en Java con Javalin detrás de **NGINX** como punto de entrada, utilizando **Consul** para el registro de réplicas, comprobación de salud (`/health`) y descubrimiento dinámico mediante **DNS SRV**, de modo que el reparto de carga, la baja y el alta de réplicas funcionen sin editar ni recargar NGINX.

## 2. Dependencias y versión de JDK
* **JDK:** Java 25 (`openjdk-25.0.1` en el entorno de desarrollo; compatible con Java 21+ según configuración del proyecto)
* **Build tool:** Apache Maven (`maven-shade-plugin` para empaquetar JARs ejecutables de los servicios)
* **Infraestructura / Contenedores:** Docker y Docker Compose
* **Servicios de infraestructura:** Consul (puerto `8500` para UI/API HTTP y DNS SRV) y NGINX (`1.27.3` o posterior, puerto público `8080`)
* **Framework / librerías Java:** Javalin (servidor HTTP/REST y `/health`), cliente HTTP estándar de Java (`java.net.http.HttpClient`) para el cliente de prueba

## 3. Estructura de la entrega y clases principales
* `load-balancer/`: Configuración de despliegue con Docker Compose (`compose.yaml` / `docker-compose.yml`) y configuración de NGINX con bloques `upstream` dinámicos (`resolver`, `zone` y `resolve`).
* `fibonacci-service/`: Microservicio Javalin que expone el cálculo de Fibonacci y el endpoint `/health`, registrándose en Consul al arrancar.
* `primes-service/`: Microservicio Javalin que expone el cálculo de números primos y el endpoint `/health`, registrándose en Consul al arrancar.
* `load-balancer-client/`: Cliente Java (`software.ulpgc.kata5.Main`) que envía peticiones a las rutas públicas expuestas por NGINX e imprime qué réplica responde en cada petición.
* `.gitignore`: Exclusión de artefactos de compilación (`target/`, `out/`, `build/`, `*.class`, `*.jar`, etc.) y archivos de IDE/rutas locales.

## 4. Topología de red, puertos y correspondencia
* **Red y puertos:** Docker Compose levanta Consul (`8500`) y NGINX (`8080`) en la red compartida del despliegue; las réplicas Java se ejecutan en `localhost` en puertos distintos (`8081`, `8082` para Fibonacci; `8091`, `8092` para Primos) anunciando direcciones/puertos alcanzables y registrándose en Consul (`http://localhost:8500`).

| Ruta pública (NGINX) | Upstream en NGINX | Servicio en Consul | Réplicas de ejemplo |
| :--- | :--- | :--- | :--- |
| `/api/v1/fibonacci/` | `[fibonacci_upstream]` | `[fibonacci_service_v1]` | `f1` (`8081`), `f2` (`8082`) |
| `/api/v1/primes/` | `[primes_upstream]` | `[primes_service_v1]` | `p1` (`8091`), `p2` (`8092`) |

## 5. Cómo compilar y ejecutar

### Paso 1: Levantar Consul y NGINX y abrir Docker Desktop 

En terminal de Intellij por ejemplo (Alt + F12):

Desde la carpeta `load-balancer` con comando cd... y ejecutar:

```powershell
docker compose up -d --wait
docker compose ps
```

Comprueba el panel de Consul en http://localhost:8500/ui y supervisar estados de réplicas.

### Paso 2: Compilar los módulos con Maven

Desde la raíz del repositorio principal (kata5):
```powershell
mvn clean package
```
(Nota: si el pom.xml raíz presenta algún problema de módulos duplicados en tu copia, puedes compilar cada módulo individualmente con mvn clean package dentro de fibonacci-service, primes-service y load-balancer-client o desde la pestaña Maven de IntelliJ)

### Paso 3: Arrancar las réplicas de los servicios

Abre una terminal independiente por réplica (cada una con su identificador único, puerto distinto y apuntando a Consul):

```powershell
# Réplica f1 (puerto 8081)
cd fibonacci-service
java -jar .\target\fibonacci-service-1.0.jar f1 localhost 8081 http://localhost:8500
```

```powershell
# Réplica f2 (puerto 8082)
cd fibonacci-service
java -jar .\target\fibonacci-service-1.0.jar f2 localhost 8082 http://localhost:8500
```

```powershell
# Réplica p1 (puerto 8091)
cd primes-service
java -jar .\target\primes-service-1.0.jar p1 localhost 8091 http://localhost:8500
```

```powershell
# Réplica p2 (puerto 8092)
cd primes-service
java -jar .\target\primes-service-1.0.jar p2 localhost 8092 http://localhost:8500
```

### Paso 4: Ejecutar el cliente de verificación

Ejecuta la clase software.ulpgc.kata5.Main del módulo load-balancer-client (desde IntelliJ con Run 'Main.main()' o con el classpath compilado correspondiente).

## 6. Comprobación del reparto, baja y alta de réplicas (con NGINX en marcha)

1. Reparto inicial: Ejecuta Main.main() y verifica que /api/v1/fibonacci/ alterna entre f1 y f2 (mismo resultado para la misma consulta, p. ej. [0,1,1,2,3,5]) y /api/v1/primes/ alterna entre p1 y p2 (mismo resultado, p. ej. [2,3,5,7,11]).

2. Baja de una réplica: Detén una réplica (por ejemplo, f2 con Ctrl + C), espera el margen de los chequeos de salud (/health) y caché DNS (unos 8–10 segundos) y ejecuta Main.main() de nuevo sin tocar NGINX: Fibonacci sigue respondiendo con las réplicas sanas (f1) y Primos sigue funcionando con normalidad.

3. Alta o recuperación de una réplica: Vuelve a arrancar f2 (o incorpora una réplica adicional en otro puerto), espera unos segundos a que pase /health y se actualice el DNS y ejecuta Main.main(): la réplica vuelve a recibir peticiones sin recargar NGINX.

## 7. Repeticiones realizadas y variaciones
La kata se repitió al menos tres veces con alcance equivalente para ganar soltura y reducir fricción técnica, manteniendo commits identificables y dejando la versión final evaluable en la rama principal (master).

## 8. Evidencias de verificación
- Reparto: Ejecución de Main.main() mostrando alternancia entre f1/f2 y p1/p2 con respuestas consistentes.


- Caída (f2 detenida): Ejecución de Main.main() tras detener f2, confirmando que Fibonacci queda servido por f1 y Primos sigue alternando entre p1 y p2 sin errores.


- Recuperación (f2 levantada): Ejecución de Main.main() tras reiniciar f2, confirmando que vuelve a entrar en el reparto.

## 9. Vídeo explicativo
Enlace al vídeo (máx. 7 minutos): https://youtu.be/uh346BQku1A?si=mf6G9f5CTMTfftpU


