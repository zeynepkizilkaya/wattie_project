# Wattie — Smart Home Energy & Telemetry Platform

Wattie is a high-performance, real-time IoT energy monitoring, tariff management, anomaly detection, and power control platform built for smart residential homes.

## 🏗️ Architecture Overview

The platform uses an event-driven, reactive microservices architecture powered by in-memory data grids and distributed streaming:

```text
[ IoT Sensors / Telemetry ] ──(Kafka)──> [ Spring Boot Core ] <──(Real-time State)──> [ Apache Ignite ]
                                                 │                                          │
                                           (PostgreSQL)                                (REST API)
                                                 │                                          │
                                         [ PostgreSQL DB ]                          [ React + Three.js UI ]
```

### Key Components

* **Frontend (`/frontend`)**: React 18, Vite, Three.js / React Three Fiber (`House3D`), Zustand, Recharts.
* **Backend Core (`/backend/wattie-core`)**: Spring Boot 3 / Java 21, REST APIs, Kafka Consumers, Apache Ignite Service Integration, JPA/Hibernate.
* **Sensors Simulator (`/backend/wattie-sensors`)**: Telemetry producer publishing live smart meter metrics to Kafka.
* **Apache Kafka**: High-throughput distributed streaming broker for IoT telemetries.
* **Apache Ignite**: In-memory data grid maintaining sub-millisecond live home states, power states, and cumulative kWh/cost aggregates.
* **PostgreSQL**: Relational storage for registered homes, devices, tariff limits, and user settings.
* **Gemini AI**: AI anomaly advisor & smart energy recommendation engine.

---

## ⚡ Key Features

* **Real-Time Telemetry & Aggregates**: Live instantaneous power (kW), cumulative energy (kWh), and dynamic financial costs (₺).
* **Power Control (AÇ/KAPAT)**: Real-time device toggling synced between UI and backend state via `PATCH /api/homes/{homeId}/appliances/{applianceId}/power`.
* **Canonical 5-Device Standard**: Standardized device list per home (`Televizyon`, `Buzdolabı`, `Computer`, `Oven`, `Lights`).
* **Tariff & Penalty Engine**: Automatic tariff state switching (`NORMAL`, `WARNING`, `PENALTY`) based on live quota usage.
* **3D Neighborhood Diorama**: Interactive Three.js/WebGL street-view visualization of smart homes.

---

## 🚀 Local Getting Started

### Prerequisites

* Java 21+
* Node.js 18+ & npm
* Docker & Docker Compose

### 1. Launch Infrastructure (PostgreSQL, Kafka, Ignite)

```bash
docker-compose up -d
```

### 2. Start Backend Core Services

```bash
cd backend/wattie-core
./mvnw spring-boot:run
```

### 3. Start Telemetry Sensor Simulator

```bash
cd backend/wattie-sensors
./mvnw spring-boot:run
```

### 4. Start Frontend Application

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173` in your browser.

---

## ☁️ Render Backend Deployment

To deploy `wattie-core` to Render as a Web Service:

1. **New Web Service** $\rightarrow$ Connect Repository `zeynepkizilkaya/wattie_project`.
2. **Root Directory**: `backend/wattie-core`
3. **Environment**: `Docker` (Render automatically uses `backend/wattie-core/Dockerfile`).
4. **Environment Variables**:

| Variable Name | Example Value / Description | Required? |
|---|---|---|
| `PORT` | `10000` (Render sets automatically) | Yes |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<render-db-host>:5432/wattie` | Yes |
| `SPRING_DATASOURCE_USERNAME` | `<db-user>` | Yes |
| `SPRING_DATASOURCE_PASSWORD` | `<db-password>` | Yes |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | `<kafka-host>:9092` | Yes |
| `IGNITE_ADDRESSES` | `<ignite-host>:10800` | Yes |
| `GEMINI_API_KEY` | `<your-gemini-api-key>` | Optional |

---

## 🧪 Testing & Validation

### Backend Unit & Integration Tests

```bash
cd backend/wattie-core
./mvnw test
```

### Frontend Build

```bash
cd frontend
npm run build
```
