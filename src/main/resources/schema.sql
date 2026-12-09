-- ============================================================================
-- FLUITRONIC S.A.C. — ESQUEMA DE BASE DE DATOS MYSQL 8.0 (fluitronic_db)
-- ============================================================================
CREATE DATABASE IF NOT EXISTS fluitronic_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE fluitronic_db;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS notificacion;
DROP TABLE IF EXISTS detalle_solicitud_compra;
DROP TABLE IF EXISTS solicitud_compra;
DROP TABLE IF EXISTS movimiento_kardex;
DROP TABLE IF EXISTS detalle_pedido;
DROP TABLE IF EXISTS pedido_material;
DROP TABLE IF EXISTS insumo_proveedor;
DROP TABLE IF EXISTS insumo_herramienta;
DROP TABLE IF EXISTS proveedor;
DROP TABLE IF EXISTS usuario;
SET FOREIGN_KEY_CHECKS = 1;

-- 1. Tabla usuario
CREATE TABLE usuario (
    id_usuario         BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre_completo    VARCHAR(150) NOT NULL,
    correo_electronico VARCHAR(120) NOT NULL UNIQUE,
    password_hash      VARCHAR(255) NOT NULL,
    rol                ENUM('ADMINISTRADOR', 'JEFE_ALMACEN', 'TECNICO_MANTENIMIENTO') NOT NULL,
    estado_activo      BOOLEAN NOT NULL DEFAULT TRUE,
    creado_en          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_usuario_rol (rol)
) ENGINE=InnoDB;

-- 2. Tabla proveedor (RUC peruano de 11 dígitos)
CREATE TABLE proveedor (
    id_proveedor      BIGINT AUTO_INCREMENT PRIMARY KEY,
    ruc               CHAR(11) NOT NULL UNIQUE,
    razon_social      VARCHAR(180) NOT NULL,
    nombre_contacto   VARCHAR(120) NOT NULL,
    telefono_contacto VARCHAR(30)  NOT NULL,
    correo_contacto   VARCHAR(120) NOT NULL,
    direccion         VARCHAR(255) NOT NULL,
    estado_activo     BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_proveedor_ruc CHECK (ruc REGEXP '^[0-9]{11}$')
) ENGINE=InnoDB;

-- 3. Tabla insumo_herramienta
CREATE TABLE insumo_herramienta (
    id_insumo           BIGINT AUTO_INCREMENT PRIMARY KEY,
    codigo_oem          VARCHAR(50)  NOT NULL UNIQUE,
    tipo_item           ENUM('REPUESTO', 'HERRAMIENTA') NOT NULL,
    descripcion_tecnica VARCHAR(255) NOT NULL,
    marca               VARCHAR(80)  NOT NULL,
    unidad_medida       VARCHAR(20)  NOT NULL,
    stock_actual        INT NOT NULL DEFAULT 0,
    stock_minimo        INT NOT NULL DEFAULT 0,
    ubicacion_anaquel   VARCHAR(40)  NOT NULL,
    estado_activo       BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_stock_no_negativo CHECK (stock_actual >= 0 AND stock_minimo >= 0),
    INDEX idx_insumo_marca (marca),
    INDEX idx_insumo_tipo (tipo_item),
    INDEX idx_insumo_desc (descripcion_tecnica(100))
) ENGINE=InnoDB;

-- 4. Tabla insumo_proveedor (Relación N:M multi-proveedor)
CREATE TABLE insumo_proveedor (
    id_insumo_proveedor     BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_insumo               BIGINT NOT NULL,
    id_proveedor            BIGINT NOT NULL,
    codigo_parte_proveedor  VARCHAR(60) NOT NULL,
    precio_referencial      DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    tiempo_entrega_dias     INT NOT NULL DEFAULT 3,
    es_proveedor_preferente BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_insumo_proveedor UNIQUE (id_insumo, id_proveedor),
    CONSTRAINT fk_ip_insumo FOREIGN KEY (id_insumo)
        REFERENCES insumo_herramienta(id_insumo) ON DELETE CASCADE,
    CONSTRAINT fk_ip_proveedor FOREIGN KEY (id_proveedor)
        REFERENCES proveedor(id_proveedor) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 5. Tabla pedido_material (Vinculado a Orden de Trabajo)
CREATE TABLE pedido_material (
    id_pedido          BIGINT AUTO_INCREMENT PRIMARY KEY,
    codigo_ot          VARCHAR(40) NOT NULL,
    id_tecnico         BIGINT NOT NULL,
    fecha_solicitud    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    estado_pedido      ENUM('PENDIENTE', 'LISTO', 'INCOMPLETO', 'DESPACHADO') NOT NULL DEFAULT 'PENDIENTE',
    servicio_terminado BOOLEAN NOT NULL DEFAULT FALSE,
    observaciones      VARCHAR(500) NULL,
    CONSTRAINT fk_pedido_tecnico FOREIGN KEY (id_tecnico)
        REFERENCES usuario(id_usuario),
    INDEX idx_pedido_estado (estado_pedido),
    INDEX idx_pedido_ot (codigo_ot)
) ENGINE=InnoDB;

-- 6. Tabla detalle_pedido
CREATE TABLE detalle_pedido (
    id_detalle_pedido         BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_pedido                 BIGINT NOT NULL,
    id_insumo                 BIGINT NULL,
    cantidad_solicitada       INT NOT NULL,
    cantidad_despachada       INT NOT NULL DEFAULT 0,
    estado_item               ENUM('DISPONIBLE', 'FALTANTE', 'NUEVO_POR_COTIZAR') NOT NULL DEFAULT 'DISPONIBLE',
    es_producto_nuevo         BOOLEAN NOT NULL DEFAULT FALSE,
    datos_referenciales_nuevo VARCHAR(255) NULL,
    CONSTRAINT chk_det_pedido_cant CHECK (cantidad_solicitada > 0 AND cantidad_despachada >= 0),
    CONSTRAINT fk_det_pedido FOREIGN KEY (id_pedido)
        REFERENCES pedido_material(id_pedido) ON DELETE CASCADE,
    CONSTRAINT fk_det_insumo FOREIGN KEY (id_insumo)
        REFERENCES insumo_herramienta(id_insumo)
) ENGINE=InnoDB;

-- 7. Tabla movimiento_kardex (Trazabilidad completa, proveedor y ajustes auditados)
CREATE TABLE movimiento_kardex (
    id_kardex            BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_insumo            BIGINT NOT NULL,
    id_usuario           BIGINT NOT NULL,
    id_proveedor         BIGINT NULL,
    tipo_movimiento      ENUM('ENTRADA', 'SALIDA', 'DEVOLUCION_HERRAMIENTA', 'AJUSTE_POSITIVO', 'AJUSTE_NEGATIVO') NOT NULL,
    cantidad             INT NOT NULL,
    stock_saldo          INT NOT NULL,
    fecha_hora           DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    documento_referencia VARCHAR(80) NOT NULL,
    motivo_justificacion VARCHAR(255) NULL,
    CONSTRAINT chk_kardex_cant CHECK (cantidad > 0 AND stock_saldo >= 0),
    CONSTRAINT fk_kardex_insumo FOREIGN KEY (id_insumo)
        REFERENCES insumo_herramienta(id_insumo),
    CONSTRAINT fk_kardex_usuario FOREIGN KEY (id_usuario)
        REFERENCES usuario(id_usuario),
    CONSTRAINT fk_kardex_proveedor FOREIGN KEY (id_proveedor)
        REFERENCES proveedor(id_proveedor),
    INDEX idx_kardex_fecha (fecha_hora),
    INDEX idx_kardex_tipo (tipo_movimiento)
) ENGINE=InnoDB;

-- 8. Tabla solicitud_compra
CREATE TABLE solicitud_compra (
    id_solicitud         BIGINT AUTO_INCREMENT PRIMARY KEY,
    codigo_requerimiento VARCHAR(30) NOT NULL UNIQUE,
    id_usuario_almacen   BIGINT NOT NULL,
    fecha_emision        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    estado               ENUM('BORRADOR', 'EMITIDA', 'ATENDIDA') NOT NULL DEFAULT 'BORRADOR',
    observaciones_taller VARCHAR(500) NULL,
    CONSTRAINT fk_sol_usuario FOREIGN KEY (id_usuario_almacen)
        REFERENCES usuario(id_usuario)
) ENGINE=InnoDB;

-- 9. Tabla detalle_solicitud_compra
CREATE TABLE detalle_solicitud_compra (
    id_det_solicitud             BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_solicitud                 BIGINT NOT NULL,
    id_insumo                    BIGINT NULL,
    cantidad_requerida           INT NOT NULL,
    id_proveedor_sugerido        BIGINT NULL,
    especificacion_tecnica_nuevo VARCHAR(255) NULL,
    CONSTRAINT chk_det_sol_cant CHECK (cantidad_requerida > 0),
    CONSTRAINT fk_det_sol_compra FOREIGN KEY (id_solicitud)
        REFERENCES solicitud_compra(id_solicitud) ON DELETE CASCADE,
    CONSTRAINT fk_det_sol_insumo FOREIGN KEY (id_insumo)
        REFERENCES insumo_herramienta(id_insumo),
    CONSTRAINT fk_det_sol_proveedor FOREIGN KEY (id_proveedor_sugerido)
        REFERENCES proveedor(id_proveedor)
) ENGINE=InnoDB;

-- 10. Tabla notificacion (Alertas persistentes en BD + despacho en vivo WebSocket CUS-07)
CREATE TABLE notificacion (
    id_notificacion BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_usuario      BIGINT NOT NULL,
    codigo_ot       VARCHAR(40) NOT NULL,
    estado          VARCHAR(40) NOT NULL,
    titulo          VARCHAR(180) NOT NULL,
    mensaje         VARCHAR(500) NOT NULL,
    leida           BOOLEAN NOT NULL DEFAULT FALSE,
    fecha_hora      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notif_usuario FOREIGN KEY (id_usuario)
        REFERENCES usuario(id_usuario) ON DELETE CASCADE,
    INDEX idx_notif_usuario_leida (id_usuario, leida, fecha_hora)
) ENGINE=InnoDB;
