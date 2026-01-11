# Saga Pattern Implementation - Monorepo

This is a monorepo implementation of the **Orchestration-based Saga pattern** using microservices architecture. Each microservice communicates asynchronously via **Apache Kafka**, and the Order Service acts as the Saga Orchestrator to coordinate and track all transactions.

## Architecture

The application consists of the following microservices:

1. **Order Service** (Port 8081) - Creates orders, acts as Saga Orchestrator, and tracks all saga transactions
2. **Payment Service** (Port 8082) - Processes payments
3. **Inventory Service** (Port 8083) - Manages inventory and reservations
4. **Shipping Service** (Port 8084) - Creates shipping labels

### Orchestration-Based Saga Flow

1. **Order Created** → Order Service (Orchestrator) creates saga transaction and publishes `OrderCreatedEvent`
2. **Parallel Processing** (Orchestrated):
   - Payment Service processes payment → publishes `PaymentProcessedEvent` → Orchestrator updates saga state
   - Inventory Service reserves inventory → publishes `InventoryReservedEvent` → Orchestrator updates saga state
3. **Shipping Created** → Orchestrator waits for both payment and inventory, then triggers shipping → Shipping Service publishes `ShippingCreatedEvent` → Orchestrator updates saga state
4. **Order Completed** → Orchestrator marks saga as COMPLETED
5. **Compensation** → If any step fails, Orchestrator triggers compensation → publishes `OrderCancelledEvent` → All services rollback → Orchestrator marks saga as COMPENSATED

### Saga Transaction Tracking

All saga transactions are tracked in the `saga_transactions` table with the following states:
- **PENDING** - Saga initiated
- **IN_PROGRESS** - Saga steps executing
- **COMPLETED** - All steps completed successfully
- **COMPENSATING** - Rollback in progress
- **COMPENSATED** - Rollback completed
- **FAILED** - Saga failed and cannot be compensated

## Prerequisites

- Java 17 or higher
- Maven 3.6+
- Docker and Docker Compose (for containerized deployment)
- Apache Kafka & Zookeeper (included in docker-compose)

## Code Quality

This project follows senior developer best practices:
- ✅ **Lombok** - Reduces boilerplate code
- ✅ **Comprehensive Logging** - SLF4J with structured logging
- ✅ **Separation of Concerns** - Clear separation between consumers, producers, and services
- ✅ **JavaDoc Documentation** - All public classes documented
- ✅ **Error Handling** - Proper exception handling throughout
- ✅ **Standardized Naming** - All queue names end with `.queue` suffix

## Local Development

### Option 1: Using Docker Compose (Recommended)

1. Start all services:
```bash
docker-compose up --build
```

2. Access services:
- Order Service: http://localhost:8081
- Payment Service: http://localhost:8082
- Inventory Service: http://localhost:8083
- Shipping Service: http://localhost:8084

### Option 2: Manual Setup

1. Start Kafka & Zookeeper (using Docker is easiest):
```bash
docker-compose up -d kafka zookeeper
```

2. Build the project:
```bash
mvn clean install
```

3. Run each service:
```bash
# Terminal 1 - Order Service
cd order-service
mvn spring-boot:run

# Terminal 2 - Payment Service
cd payment-service
mvn spring-boot:run

# Terminal 3 - Inventory Service
cd inventory-service
mvn spring-boot:run

# Terminal 4 - Shipping Service
cd shipping-service
mvn spring-boot:run
```

## API Usage

### Create an Order

```bash
curl -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "user-123",
    "shippingAddress": "123 Main St, City, Country",
    "items": [
      {
        "productId": 1,
        "quantity": 2,
        "price": 999.99
      },
      {
        "productId": 2,
        "quantity": 1,
        "price": 29.99
      }
    ]
  }'
```

### Get Order Status

```bash
curl http://localhost:8081/api/orders/{orderId}
```

### View All Saga Transactions

```bash
curl http://localhost:8081/api/sagas
```

### Get Saga Transaction by Order ID

```bash
curl http://localhost:8081/api/sagas/{orderId}
```

### Get Saga Transactions by Status

```bash
# Get all completed sagas
curl http://localhost:8081/api/sagas/status/COMPLETED

# Get all in-progress sagas
curl http://localhost:8081/api/sagas/status/IN_PROGRESS

# Get all compensated sagas
curl http://localhost:8081/api/sagas/status/COMPENSATED
```

Available statuses: `PENDING`, `IN_PROGRESS`, `COMPLETED`, `COMPENSATING`, `COMPENSATED`, `FAILED`

## Testing the Saga Pattern

### Successful Flow

Create an order with total amount ≤ 1000 (payment will succeed):
```bash
curl -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "user-123",
    "shippingAddress": "123 Main St",
    "items": [
      {
        "productId": "PROD-001",
        "quantity": 1,
        "price": 500.00
      }
    ]
  }'
```

### Payment Failure Scenario

Create an order with total amount > 1000 (payment will fail):
```bash
curl -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "user-123",
    "shippingAddress": "123 Main St",
    "items": [
      {
        "productId": "PROD-001",
        "quantity": 2,
        "price": 600.00
      }
    ]
  }'
```

This will trigger the compensation flow and cancel the order.

## Project Structure

```
saga-pattern/
├── common/                    # Shared events and DTOs
├── order-service/            # Order microservice
├── payment-service/          # Payment microservice
├── inventory-service/        # Inventory microservice
├── shipping-service/         # Shipping microservice
├── docker-compose.yml        # Docker Compose configuration
└── pom.xml                   # Parent POM
```

## Saga Sequence Diagram

![Saga Flow Diagram](sequence_diagram.png)

## Saga Transaction Table

The `saga_transactions` table tracks:
- **Saga ID** - Unique identifier for the saga
- **Order ID** - Associated order
- **Status** - Current saga status
- **Current Step** - Current step being executed
- **Failure Reason** - Reason if saga failed
- **Timestamps** - Started, completed, updated times
- **Steps** - All saga steps with their statuses

Each saga step tracks:
- **Step Name** - Name of the step (e.g., PROCESS_PAYMENT)
- **Service Name** - Which service executed the step
- **Status** - Step status (PENDING, IN_PROGRESS, COMPLETED, FAILED, COMPENSATED)
- **Error Message** - Error if step failed
- **Timestamps** - Started and completed times

## Monitoring

- **Container Logs**: Use `docker logs -f [service-name]` to view processing logs.
- **Kafka Topics**: Connect to the Kafka container to list topics:
  ```bash
  docker exec -it saga-kafka kafka-topics --list --bootstrap-server localhost:9092
  ```

## Technologies Used

- **Spring Boot 3.2.0** - Microservices framework
- **Spring Kafka** - Apache Kafka integration
- **Spring Data JPA** - Data persistence
- **H2 Database** - In-memory database (for demo)
- **Apache Kafka** - Message broker
- **Maven** - Build tool
- **Docker** - Containerization

## Saga Orchestration Features

- **Centralized Coordination**: Order Service acts as the orchestrator
- **Transaction Tracking**: All saga transactions stored in `saga_transactions` table
- **Step Tracking**: Each step tracked in `saga_steps` table with status
- **State Management**: Complete visibility into saga state and progress
- **Compensation Tracking**: All compensation steps are tracked
- **Query Interface**: REST API to view all saga transactions and their states

## Notes

- Each service uses an in-memory H2 database for simplicity
- In production, replace with proper databases (PostgreSQL, MySQL, etc.)
- Payment processing is simulated (fails if amount > 1000)
- Inventory service initializes with sample products on startup
- All services are stateless and can be scaled horizontally
- Saga orchestrator tracks all transactions in the database for monitoring and debugging

## License

This project is for educational purposes.

