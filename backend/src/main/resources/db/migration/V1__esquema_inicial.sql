-- POS Renacer · esquema inicial
-- Dinero en COP: bigint (sin decimales). Cantidades: numeric(12,3) (para libras).
-- IDs: UUID generados en el cliente. Stock y saldo de fiado NO se guardan: se calculan.

CREATE TABLE usuario (
    id            uuid PRIMARY KEY,
    nombre        varchar(100) NOT NULL,
    username      varchar(50)  NOT NULL UNIQUE,
    password_hash varchar(100) NOT NULL,
    rol           varchar(10)  NOT NULL CHECK (rol IN ('DUENO', 'CAJERO')),
    activo        boolean      NOT NULL DEFAULT true,
    creado_en     timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE categoria (
    id          uuid PRIMARY KEY,
    nombre      varchar(80) NOT NULL UNIQUE,
    descripcion text
);

CREATE TABLE proveedor (
    id        uuid PRIMARY KEY,
    nombre    varchar(120) NOT NULL,
    telefono  varchar(30),
    direccion text,
    activo    boolean NOT NULL DEFAULT true
);

CREATE TABLE producto (
    id           uuid PRIMARY KEY,
    nombre       varchar(120) NOT NULL,
    alias        varchar(200),                 -- p. ej. "pola" para cerveza
    categoria_id uuid REFERENCES categoria (id),
    proveedor_id uuid REFERENCES proveedor (id),
    precio_venta bigint NOT NULL CHECK (precio_venta >= 0),
    costo        bigint NOT NULL DEFAULT 0 CHECK (costo >= 0),
    stock_minimo numeric(12, 3) NOT NULL DEFAULT 0,
    unidad       varchar(10) NOT NULL DEFAULT 'UND' CHECK (unidad IN ('UND', 'LB', 'POR_VALOR')),
    favorito     boolean NOT NULL DEFAULT false,
    activo       boolean NOT NULL DEFAULT true,
    version      bigint  NOT NULL DEFAULT 0
);
CREATE INDEX idx_producto_nombre ON producto (lower(nombre));

CREATE TABLE cliente (
    id           uuid PRIMARY KEY,
    nombre       varchar(120) NOT NULL,
    apodo        varchar(120),                 -- "el del taller"
    telefono     varchar(30),
    limite_fiado bigint  NOT NULL DEFAULT 0 CHECK (limite_fiado >= 0),
    bloqueado    boolean NOT NULL DEFAULT false,
    creado_en    timestamptz NOT NULL DEFAULT now(),
    version      bigint  NOT NULL DEFAULT 0
);

CREATE TABLE turno_caja (
    id               uuid PRIMARY KEY,
    usuario_id       uuid NOT NULL REFERENCES usuario (id),
    abierto_en       timestamptz NOT NULL,
    base             bigint NOT NULL CHECK (base >= 0),
    cerrado_en       timestamptz,
    efectivo_esperado bigint,
    efectivo_contado  bigint,
    diferencia        bigint
);
-- Solo un turno abierto a la vez
CREATE UNIQUE INDEX uq_turno_abierto ON turno_caja ((true)) WHERE cerrado_en IS NULL;

CREATE TABLE salida_caja (
    id            uuid PRIMARY KEY,
    turno_caja_id uuid NOT NULL REFERENCES turno_caja (id),
    usuario_id    uuid NOT NULL REFERENCES usuario (id),
    monto         bigint NOT NULL CHECK (monto > 0),
    motivo        varchar(200) NOT NULL,
    fecha         timestamptz NOT NULL
);

CREATE TABLE venta (
    id                uuid PRIMARY KEY,
    fecha             timestamptz NOT NULL,
    usuario_id        uuid NOT NULL REFERENCES usuario (id),
    turno_caja_id     uuid NOT NULL REFERENCES turno_caja (id),
    cliente_id        uuid REFERENCES cliente (id),   -- solo si hay fiado
    subtotal          bigint NOT NULL CHECK (subtotal >= 0),
    redondeo          bigint NOT NULL DEFAULT 0,      -- ajuste aplicado al total
    total             bigint NOT NULL CHECK (total >= 0),
    estado            varchar(12) NOT NULL DEFAULT 'COMPLETADA' CHECK (estado IN ('COMPLETADA', 'ANULADA')),
    motivo_anulacion  varchar(200),
    anulada_por       uuid REFERENCES usuario (id),
    anulada_en        timestamptz
);
CREATE INDEX idx_venta_fecha ON venta (fecha);
CREATE INDEX idx_venta_turno ON venta (turno_caja_id);

CREATE TABLE detalle_venta (
    id              uuid PRIMARY KEY,
    venta_id        uuid NOT NULL REFERENCES venta (id),
    producto_id     uuid NOT NULL REFERENCES producto (id),
    descripcion     varchar(120),                     -- para «Varios»
    cantidad        numeric(12, 3) NOT NULL CHECK (cantidad > 0),
    precio_unitario bigint NOT NULL CHECK (precio_unitario >= 0),  -- copiado al vender
    subtotal        bigint NOT NULL CHECK (subtotal >= 0)
);
CREATE INDEX idx_detalle_venta ON detalle_venta (venta_id);
CREATE INDEX idx_detalle_producto ON detalle_venta (producto_id);

CREATE TABLE pago (
    id       uuid PRIMARY KEY,
    venta_id uuid NOT NULL REFERENCES venta (id),
    medio    varchar(10) NOT NULL CHECK (medio IN ('EFECTIVO', 'NEQUI', 'DAVIPLATA', 'BREB', 'FIADO')),
    monto    bigint NOT NULL CHECK (monto > 0),
    recibido bigint,                                  -- solo efectivo
    cambio   bigint
);
CREATE INDEX idx_pago_venta ON pago (venta_id);

CREATE TABLE movimiento_inventario (
    id             uuid PRIMARY KEY,
    producto_id    uuid NOT NULL REFERENCES producto (id),
    proveedor_id   uuid REFERENCES proveedor (id),
    usuario_id     uuid REFERENCES usuario (id),
    tipo           varchar(10) NOT NULL CHECK (tipo IN ('VENTA', 'COMPRA', 'AJUSTE', 'MERMA')),
    cantidad       numeric(12, 3) NOT NULL CHECK (cantidad <> 0),  -- con signo: VENTA negativa, COMPRA positiva
    costo_unitario bigint,
    fecha          timestamptz NOT NULL,
    referencia     varchar(80),                       -- p. ej. id de la venta
    nota           text
);
CREATE INDEX idx_mov_inv_producto ON movimiento_inventario (producto_id, fecha);

CREATE TABLE movimiento_fiado (
    id             uuid PRIMARY KEY,
    cliente_id     uuid NOT NULL REFERENCES cliente (id),
    tipo           varchar(6) NOT NULL CHECK (tipo IN ('CARGO', 'ABONO')),
    monto          bigint NOT NULL CHECK (monto > 0),
    medio          varchar(10) CHECK (medio IN ('EFECTIVO', 'NEQUI', 'DAVIPLATA', 'BREB')),  -- del abono
    venta_id       uuid REFERENCES venta (id),
    registrado_por uuid NOT NULL REFERENCES usuario (id),
    autorizado_por uuid REFERENCES usuario (id),      -- si pasó el límite o tenía mora
    fecha          timestamptz NOT NULL,
    nota           varchar(200)
);
CREATE INDEX idx_mov_fiado_cliente ON movimiento_fiado (cliente_id, fecha);
