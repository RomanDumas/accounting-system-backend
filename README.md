# AccountingSystem — Backend

Серверна частина програмного комплексу автоматизації роздрібної торгівлі, складського обліку, фіскалізації (ПРРО) та касових операцій **AccountingSystem**.

Реалізована на Java 21 та Spring Boot 3.5 за архітектурою **Feature-based Modular Monolith** у кореневому пакеті `com.accountingsystem`.

---

## 1. Стек технологій

- **Мова та платформа:** Java 21, Spring Boot `3.5.14`, Maven Wrapper (`mvnw` / `mvnw.cmd`)
- **Персистентність та БД:** Spring Data JPA (Hibernate, стратегія успадкування `InheritanceType.JOINED`), PostgreSQL, Flyway (`V1`–`V3`)
- **Безпека та валідація:** Spring Security (Stateless HTTP Basic, BCrypt, RBAC `ADMIN` / `CASHIER`, CORS для `http://localhost:5173`), Jakarta Bean Validation
- **Планувальник:** Spring Scheduling (`@EnableScheduling` / `@Scheduled`)
- **PDF та документація API:** LibrePDF OpenPDF `2.0.3` (чеки, X/Z-звіти, цінники, бланки складу), Springdoc OpenAPI `2.8.8` (Swagger UI)
- **Утиліти та тести:** Lombok, MapStruct `1.6.3`, JUnit 5, Mockito, Spring Security Test

---

## 2. Архітектура пакетів (`src/main/java/com/accountingsystem/`)

Публічні контракти взаємодії між модулями розміщені в корені кожного бізнес-модуля, а внутрішня логіка ізольована в підпакетах `controller`, `dto`, `domain`, `repository` та `service`:

```text
com.accountingsystem
├── AccountingSystemApplication.java         # Точка входу (@SpringBootApplication, @EnableScheduling)
├── common/
│   ├── exception/                           # GlobalExceptionHandler (ApiError, ProblematicReceiptsApiError)
│   └── pdf/                                 # PdfFontHelper (підтримка кирилиці в OpenPDF)
├── config/                                  # SecurityConfig, OpenApiConfig, DataSeeder
├── core/                                    # Публічний контракт: IPriceSyncReceiver
│   ├── controller/                          # AdminController
│   ├── dto/                                 # AdminDtos
│   └── service/                             # AccountingSystem, DateRange, SalesAnalytics
├── pos/                                     # Публічні контракти: IPOSOperations, IShiftAutoClose
│   ├── controller/                          # PosController
│   ├── dto/                                 # PosDtos, PosMapper
│   ├── domain/                              # CashRegister, CashierCashRegister, SelfServiceCashRegister,
│   │                                        # Receipt, ReceiptItem, Shift, FiscalReport, XReport, ZReport,
│   │                                        # CashDenomination, CashOperation, CashOperationType,
│   │                                        # PaymentType, ReceiptStatus, RegisterMode, TerminalState
│   ├── repository/                          # CashRegisterRepository, CashierCashRegisterRepository,
│   │                                        # SelfServiceCashRegisterRepository, ReceiptRepository,
│   │                                        # ShiftRepository, FiscalReportRepository, XReportRepository,
│   │                                        # ZReportRepository, CashOperationRepository
│   └── service/                             # POSOperationsService, TerminalStateMachine,
│                                            # AutoShiftCloser, ProblematicReceiptsException
├── warehouse/                               # Публічні контракти: IWarehouseService, IInventoryDeduction
│   ├── controller/                          # WarehouseController, DirectoryController
│   ├── dto/                                 # WarehouseDtos, WarehouseMapper
│   ├── domain/                              # Warehouse, StockDocument, InventoryAct, WriteOffDocument,
│   │                                        # StockTransfer, SupplyOrder, StockItem, Supplier, Store,
│   │                                        # DocumentStatus, TransferStatus, DiscrepancyResolution, WriteOffReason
│   ├── repository/                          # WarehouseRepository, StockDocumentRepository, InventoryActRepository,
│   │                                        # WriteOffDocumentRepository, StockTransferRepository, SupplyOrderRepository,
│   │                                        # StockItemRepository, SupplierRepository, StoreRepository
│   └── service/                             # WarehouseService, WarehouseDocumentPdfExporter
├── catalog/                                 # Публічний контракт: IProductCatalog
│   ├── controller/                          # CatalogController
│   ├── dto/                                 # CatalogDtos, CatalogMapper
│   ├── domain/                              # Product, RegularProduct, LooseProduct, AlcoProduct,
│   │                                        # TobaccoProduct, FoodServiceProduct, Ingredient,
│   │                                        # Sellable, AgeRestricted, ProductCategory, UnitOfMeasure
│   ├── repository/                          # ProductRepository, FoodServiceProductRepository, IngredientRepository
│   └── service/                             # ProductCatalogService
├── users/                                   # Публічні контракти: IUserAccess, ILoyaltyService
│   ├── controller/                          # AuthController, LoyaltyController
│   ├── dto/                                 # UserDtos, UserMapper
│   ├── domain/                              # User, Client, Employee, EmployeeRole
│   ├── repository/                          # UserRepository, ClientRepository, EmployeeRepository
│   └── service/                             # UserAndLoyaltyService, EmployeeUserDetailsService, CurrentEmployeeProvider
├── pricetag/                                # Публічні контракти: IPriceTagService, ITagPrinterDriver
│   ├── controller/                          # PriceTagController
│   ├── dto/                                 # PriceTagDtos
│   ├── domain/                              # PriceTag, TagSize
│   ├── repository/                          # PriceTagRepository
│   └── service/                             # PriceTagManager, PriceTagCreator, TagPrinter
└── integration/
    ├── fiscal/                              # IFiscalGateway, TaxServicePRRO (імітація збою ПРРО)
    ├── network/                             # CentralNetworkServer
    ├── scheduler/                           # SystemScheduler (@Scheduled closeAllShifts)
    └── hardware/                            # ReceiptPrinter, BankPOSTerminal, BarcodeScanner
```

---

## 3. База даних та міграції Flyway

Проєкт підключається до локального PostgreSQL (без Docker). Перед запуском переконайтеся, що на порту `5432` створена база даних:

```sql
CREATE DATABASE accounting_system ENCODING 'UTF8';
```

### Конфігурація (`src/main/resources/application.yml`)
- **Порт сервера:** `8080`
- **JDBC URL:** `jdbc:postgresql://localhost:5432/accounting_system`
- **Username / Password:** `postgres` / `${DB_PASSWORD:10112006Dr}`
- **Hibernate:** `spring.jpa.hibernate.ddl-auto=validate`, `open-in-view=false`
- **Flyway (`classpath:db/migration`):**
  1. `V1__init_schema.sql` — базова схема таблиць каталогу (`JOINED`), користувачів, кас, чеків, фіскальних звітів, складу, документів і цінників.
  2. `V2__warehouse_pos_enhancements.sql` — одиниці виміру `unit_of_measure`, прив’язка асортименту постачальників `supplier_products`, довідник магазинів `stores`, журнал готівкових операцій `cash_operations`.
  3. `V3__pos_excise_foodservice_analytics.sql` — поля акцизної марки та опцій позицій чека (`excise_stamp`, `item_options`), МРЦ для тютюну (`mrc_prices`) та матричні метадані фудсервісу.
- **Додаткові параметри `accounting.*`:**
  - `accounting.store-id: 1` — ідентифікатор поточного магазину
  - `accounting.prints-dir: ./output/prints` — директорія збереження PDF-чеків, звітів та цінників
  - `accounting.scheduler.auto-close-cron: "0 59 23 * * *"` — розклад автозакриття відкритих змін
  - `accounting.prro.simulate-failure: false` — початковий стан симулятора збою ПРРО

---

## 4. Запуск та тестування

### Запуск бекенду (`http://localhost:8080`)
У директорії `backend/`:

**Windows (PowerShell):**
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.11" # за потреби вкажіть шлях до JDK 21
.\mvnw.cmd spring-boot:run
```

**Linux / macOS:**
```bash
./mvnw spring-boot:run
```

### Корисні адреси після старту
- **REST API Base URL:** `http://localhost:8080/api`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`

### Запуск тестів (JUnit 5 + Mockito)
У директорії `backend/`:
```powershell
.\mvnw.cmd clean test
```

Тестові набори в `src/test/java/com/accountingsystem/`:
- `pos.service.PosFiscalPrroAndZReportTest` — офлайн-стійкість ПРРО (`UNFISCALIZED_SUCCESS`), інкасація та формування `ZReport` із `zeroOutRegister()`.
- `pos.service.PosFoodServiceAndSelfServiceTest` — перевірка та списання інгредієнтів `FoodServiceProduct`, блокування `AgeRestricted` і готівки на `SelfServiceCashRegister`.
- `warehouse.service.WarehouseInventoryAndTransferTest` — повний цикл акту інвентаризації та стратегії розбіжностей переміщень (`RETURN_TO_SENDER`, `WRITE_OFF_AS_LOSS`).

---

## 5. Основні групи REST API

Усі запити до `/api/**` захищені HTTP Basic автентифікацією (Swagger UI доступний без авторизації).

| Група ендпоінтів | Контролер | Призначення |
| :--- | :--- | :--- |
| `/api/auth/**` | `AuthController` | Профіль поточного працівника (`/me`), перелік працівників (`ADMIN`) |
| `/api/loyalty/**` | `LoyaltyController` | Пошук, перелік та реєстрація клієнтів програми лояльності |
| `/api/catalog/**` | `CatalogController` | Каталог товарів, пошук за штрихкодом, перелік інгредієнтів |
| `/api/pos/**` | `PosController` | Стан каси, зміна режиму, відкриття/закриття зміни, сканування, оплата, відкладені чеки, повернення, `cash-in`/`cash-out`, проблемні чеки, X/Z-звіти, симулятори |
| `/api/warehouse/**` | `WarehouseController` | Інвентаризація, списання, поставки, переміщення та PDF-форми (`/pdf`) |
| `/api/stores`, `/api/suppliers/**` | `DirectoryController` | Довідник магазинів, постачальники та їхній асортимент |
| `/api/pricetags/**` | `PriceTagController` | Нічні зміни цін та генерація PDF-цінників (ранкові, тютюнові, довільні) |
| `/api/admin/**`, `/api/central-server/**`, `/api/prints/**` | `AdminController` | Аналітика продажів, ручна інкасація, синхронізація цін, завантаження PDF |

### Початкові облікові записи (`DataSeeder`)
- **`ADMIN`:** логін `admin`, пароль `admin123`, бейдж `EMP-ADMIN-001`
- **`CASHIER`:** логін `cashier`, пароль `cashier123`, бейдж `EMP-CASH-001`
