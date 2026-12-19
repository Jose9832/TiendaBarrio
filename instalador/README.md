# Instalador para el PC de la tienda

Un solo archivo, `TiendaRenacer-Instalador.exe`, deja la tienda funcionando en un PC con Windows 10 u 11:
**sin internet**, sin que el servidor se duerma y con respaldo diario. Lleva Java 21 y PostgreSQL 17 por dentro,
así que no hace falta instalar nada antes.

```
C:\TiendaRenacer
 ├─ app.jar        programa + página (el backend entrega la página y la API en http://localhost:8080)
 ├─ jre\           Java 21 (Temurin)
 ├─ pgsql\         PostgreSQL 17, solo para la tienda: servicio «TiendaRenacerDB», puerto 5440, solo localhost
 ├─ datos\pg\      la base de datos            (no se borra al desinstalar)
 ├─ config\        claves y configuración      (solo administradores)
 ├─ respaldos\     pg_dump diario a las 10 p. m., guarda 14 días
 ├─ logs\          tienda.log e instalacion.log
 └─ navegador\     perfil de la ventana «Tienda RENACER» (Edge en modo app)
```

## 1. Armar el instalador (PC del desarrollador)

Requisitos: Node, JDK 21, internet la primera vez e Inno Setup 6 (`winget install JRSoftware.InnoSetup`).

```powershell
cd C:\GitHub\TiendaBarrio
powershell -ExecutionPolicy Bypass -File instalador\empaquetar.ps1 -Version 1.0.0
```

Compila la página y el programa, baja Java y PostgreSQL (verificando su checksum; quedan en `instalador\cache`)
y deja `instalador\salida\TiendaRenacer-Instalador.exe`. Sin Inno Setup deja un `.zip` con lo mismo.

## 2. Instalar en la tienda

1. Copiar el `.exe` al PC (USB) y abrirlo; acepta el permiso de administrador.
2. Escribir usuario y clave del dueño. Opcional: *Imprimir los recibos directo* (Edge con `--kiosk-printing`:
   el recibo sale sin diálogo en la impresora **predeterminada**).
3. Al final, una ventana configura la base (2 a 3 minutos) y muestra la dirección para los celulares del WiFi.

**Actualizar:** armar el `.exe` nuevo (subir `-Version`) y abrirlo en el PC. Detiene el programa, cambia los
archivos y conserva base, configuración y respaldos.
**Desinstalar:** Configuración de Windows → Aplicaciones → Tienda RENACER. La base queda en `C:\TiendaRenacer\datos`.

## 3. Después de instalar

- **Respaldo fuera del PC:** en `config\application.properties`, cambiar `pos.respaldo.directorio` por una carpeta
  de OneDrive o Google Drive (con `/`) y reiniciar el PC.
- **Ver la tienda desde la casa:** Tailscale (gratis) en el PC y en el celular del dueño, con la misma cuenta;
  luego `http://<nombre-del-pc>:8080`.
- **Problemas:** `logs\instalacion.log` (instalación) y `logs\tienda.log` (programa). Reiniciar el programa:
  Programador de tareas → «Tienda RENACER» → Finalizar / Ejecutar. La base: servicio «TiendaRenacerDB».
