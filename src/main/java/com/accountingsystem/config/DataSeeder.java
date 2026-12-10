package com.accountingsystem.config;

import com.accountingsystem.catalog.domain.AlcoProduct;
import com.accountingsystem.catalog.domain.FoodServiceProduct;
import com.accountingsystem.catalog.domain.Ingredient;
import com.accountingsystem.catalog.domain.LooseProduct;
import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.RegularProduct;
import com.accountingsystem.catalog.domain.TobaccoProduct;
import com.accountingsystem.catalog.domain.UnitOfMeasure;
import com.accountingsystem.catalog.repository.IngredientRepository;
import com.accountingsystem.catalog.repository.ProductRepository;
import com.accountingsystem.pos.domain.CashierCashRegister;
import com.accountingsystem.pos.domain.RegisterMode;
import com.accountingsystem.pos.domain.SelfServiceCashRegister;
import com.accountingsystem.pos.domain.TerminalState;
import com.accountingsystem.pos.repository.CashierCashRegisterRepository;
import com.accountingsystem.pos.repository.SelfServiceCashRegisterRepository;
import com.accountingsystem.users.domain.Client;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.EmployeeRole;
import com.accountingsystem.users.repository.ClientRepository;
import com.accountingsystem.users.repository.EmployeeRepository;
import com.accountingsystem.warehouse.domain.DocumentStatus;
import com.accountingsystem.warehouse.domain.StockItem;
import com.accountingsystem.warehouse.domain.StockTransfer;
import com.accountingsystem.warehouse.domain.Store;
import com.accountingsystem.warehouse.domain.TransferStatus;
import com.accountingsystem.warehouse.domain.Warehouse;
import com.accountingsystem.warehouse.repository.StockTransferRepository;
import com.accountingsystem.warehouse.repository.StoreRepository;
import com.accountingsystem.warehouse.repository.SupplierRepository;
import com.accountingsystem.warehouse.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Idempotent initial data seeder populating stores, employees (ADMIN & CASHIER), loyalty clients,
 * cash registers, 30+ retail products across all 6 categories, tobacco MRC excise price options,
 * complete FoodService matrix (Hot Dogs, Hot Drinks, Cold Drinks, Desserts) with warehouse ingredients,
 * specialized suppliers bound to their product assortments, and a sample incoming transfer.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final EmployeeRepository employeeRepository;
    private final ClientRepository clientRepository;
    private final CashierCashRegisterRepository cashierRegisterRepository;
    private final SelfServiceCashRegisterRepository selfServiceRegisterRepository;
    private final ProductRepository productRepository;
    private final IngredientRepository ingredientRepository;
    private final WarehouseRepository warehouseRepository;
    private final SupplierRepository supplierRepository;
    private final StoreRepository storeRepository;
    private final StockTransferRepository stockTransferRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        seedStores();
        Employee admin = seedEmployees();
        seedClients();
        seedRegisters();
        List<Product> products = seedCatalog();
        Warehouse warehouse = seedWarehouse(products);
        seedSuppliers(products);
        seedIncomingTransfer(admin, warehouse, products);
        log.info("DataSeeder verification complete (total catalog records: {}).", products.size());
    }

    private void seedStores() {
        List<Store> defaults = List.of(
                new Store(1, "Магазин #1 (Центральний)", "м. Київ, вул. Хрещатик, 22"),
                new Store(2, "Магазин #2 (Поділ)", "м. Київ, вул. Сагайдачного, 15"),
                new Store(3, "Магазин #3 (Оболонь)", "м. Київ, просп. Оболонський, 18")
        );
        for (Store store : defaults) {
            if (!storeRepository.existsById(store.getId())) {
                storeRepository.save(store);
            }
        }
    }

    private Employee seedEmployees() {
        Employee admin = employeeRepository.findByUsername("admin").orElseGet(() -> {
            Employee e = new Employee();
            e.setName("Олександр Адміністратор");
            e.setNumber("+380671110001");
            e.setUsername("admin");
            e.setPasswordHash(passwordEncoder.encode("admin123"));
            e.setRole(EmployeeRole.ADMIN);
            e.setBadgeBarcode("EMP-ADMIN-001");
            return employeeRepository.save(e);
        });

        if (employeeRepository.findByUsername("cashier").isEmpty()) {
            Employee cashier = new Employee();
            cashier.setName("Ірина Касир");
            cashier.setNumber("+380671110002");
            cashier.setUsername("cashier");
            cashier.setPasswordHash(passwordEncoder.encode("cashier123"));
            cashier.setRole(EmployeeRole.CASHIER);
            cashier.setBadgeBarcode("EMP-CASH-001");
            employeeRepository.save(cashier);
        }
        return admin;
    }

    private void seedClients() {
        if (clientRepository.count() > 0) {
            return;
        }
        Client c1 = new Client();
        c1.setName("Олена Коваленко");
        c1.setNumber("+380672223344");
        c1.setPoints(150);
        c1.setLoyaltyCardBarcode("2900000000001");

        Client c2 = new Client();
        c2.setName("Максим Шевченко");
        c2.setNumber("+380935556677");
        c2.setPoints(60);
        c2.setLoyaltyCardBarcode("2900000000002");

        clientRepository.saveAll(List.of(c1, c2));
    }

    private void seedRegisters() {
        if (cashierRegisterRepository.count() == 0) {
            CashierCashRegister cashierRegister = new CashierCashRegister();
            cashierRegister.setMode(RegisterMode.CASHIER_MODE);
            cashierRegister.setTerminalState(TerminalState.LOCKED_SHIFT_CLOSED);
            cashierRegisterRepository.save(cashierRegister);
        }
        if (selfServiceRegisterRepository.count() == 0) {
            SelfServiceCashRegister selfService = new SelfServiceCashRegister();
            selfService.setMode(RegisterMode.SELF_SERVICE_MODE);
            selfService.setTerminalState(TerminalState.LOCKED_SHIFT_CLOSED);
            selfService.setAgeApproved(false);
            selfServiceRegisterRepository.save(selfService);
        }
    }

    private List<Product> seedCatalog() {
        LocalDateTime older = LocalDateTime.now().minusDays(3);
        LocalDateTime overnight = LocalDateTime.now().minusHours(2);

        // 1. DAIRY (6 items)
        ensureProduct("4820001000011", () -> regular("4820001000011", "Молоко Ферма 2.5% 900мл",
                ProductCategory.DAIRY, "32.00", "44.50", 40f, UnitOfMeasure.PCS, overnight));
        ensureProduct("4820001000028", () -> regular("4820001000028", "Сир Голландський 200г",
                ProductCategory.DAIRY, "68.00", "89.00", 25f, UnitOfMeasure.PCS, older));
        ensureProduct("4820001000035", () -> regular("4820001000035", "Кефір Галичина 2.5% 870г",
                ProductCategory.DAIRY, "34.00", "46.00", 30f, UnitOfMeasure.PCS, older));
        ensureProduct("4820001000042", () -> regular("4820001000042", "Йогурт Активіа Персик 290г",
                ProductCategory.DAIRY, "28.00", "39.50", 36f, UnitOfMeasure.PCS, older));
        ensureProduct("4820001000059", () -> regular("4820001000059", "Сметана Президент 15% 350г",
                ProductCategory.DAIRY, "36.00", "49.00", 28f, UnitOfMeasure.PCS, older));
        ensureProduct("4820001000066", () -> regular("4820001000066", "Масло Селянське 73% 200г",
                ProductCategory.DAIRY, "72.00", "94.00", 24f, UnitOfMeasure.PCS, overnight));

        // 2. MEAT (5 items, incl. loose kg)
        ensureProduct("4820002000018", () -> regular("4820002000018", "Ковбаса Лікарська 500г",
                ProductCategory.MEAT, "105.00", "139.00", 18f, UnitOfMeasure.PCS, older));
        ensureProduct("4820002000025", () -> loose("4820002000025", "Філе куряче вагове",
                ProductCategory.MEAT, "140.00", "185.00", 15f, 0.5f, overnight));
        ensureProduct("4820002000032", () -> regular("4820002000032", "Сосиски Віденські 350г",
                ProductCategory.MEAT, "78.00", "104.00", 22f, UnitOfMeasure.PCS, older));
        ensureProduct("4820002000049", () -> regular("4820002000049", "Бекон сирокопчений 150г",
                ProductCategory.MEAT, "62.00", "85.00", 20f, UnitOfMeasure.PCS, older));
        ensureProduct("4820002000056", () -> loose("4820002000056", "Свинина ошийок вагова",
                ProductCategory.MEAT, "175.00", "229.00", 12f, 0.5f, older));

        // 3. SNACKS (6 items, incl. loose kg)
        ensureProduct("4820003000015", () -> regular("4820003000015", "Чіпси Люкс Сметана-Цибуля 133г",
                ProductCategory.SNACKS, "38.00", "54.00", 60f, UnitOfMeasure.PCS, older));
        ensureProduct("4820003000022", () -> loose("4820003000022", "Арахіс смажений солоний",
                ProductCategory.SNACKS, "160.00", "220.00", 10f, 0.25f, older));
        ensureProduct("4820003000039", () -> loose("4820003000039", "Фісташки смажені вагові",
                ProductCategory.SNACKS, "420.00", "560.00", 8f, 0.2f, older));
        ensureProduct("4820003000046", () -> regular("4820003000046", "Сухарики Флінт Краб 70г",
                ProductCategory.SNACKS, "16.00", "24.50", 75f, UnitOfMeasure.PCS, older));
        ensureProduct("4820003000053", () -> regular("4820003000053", "Шоколад Milka Молочний 85г",
                ProductCategory.SNACKS, "41.00", "58.00", 48f, UnitOfMeasure.PCS, older));
        ensureProduct("4820003000060", () -> regular("4820003000060", "Печиво Oreo Оригінальне 95г",
                ProductCategory.SNACKS, "27.00", "39.00", 52f, UnitOfMeasure.PCS, older));

        // 4. ALCOHOL (6 items — beer, wines, spirits)
        ensureProduct("4820004000012", () -> alco("4820004000012", "Пиво Львівське 1715 0.5л",
                "24.00", "36.00", 50f, "ALC-UA-1715001", older));
        ensureProduct("4820004000029", () -> alco("4820004000029", "Вино Villa Krim сухе 0.75л",
                "135.00", "189.00", 20f, "ALC-UA-750002", older));
        ensureProduct("4820004000036", () -> alco("4820004000036", "Вино Shabo Каберне 0.75л",
                "148.00", "209.00", 18f, "ALC-UA-750003", older));
        ensureProduct("4820004000043", () -> alco("4820004000043", "Горілка Nemiroff De Luxe 0.5л",
                "118.00", "159.00", 30f, "ALC-UA-500004", older));
        ensureProduct("4820004000050", () -> alco("4820004000050", "Коньяк Aznauri 5* 0.5л",
                "162.00", "219.00", 16f, "ALC-UA-500005", older));
        ensureProduct("4820004000067", () -> alco("4820004000067", "Віскі Jameson 0.7л",
                "610.00", "789.00", 10f, "ALC-UA-700006", older));

        // 5. TABACCO (5 items with MRC excise prices)
        ensureTobacco("4820005000019", "Сигарети Marlboro Gold",
                "95.00", "118.00", 45f, 12.5f, "105.00,112.00,118.00", overnight);
        ensureTobacco("4820005000026", "Стіки HEETS Amber",
                "88.00", "109.00", 35f, 11.0f, "98.00,105.00,109.00", older);
        ensureTobacco("4820005000033", "Сигарети Parliament Aqua Blue",
                "102.00", "128.00", 30f, 13.5f, "115.00,122.00,128.00", older);
        ensureTobacco("4820005000040", "Сигарети Camel Blue",
                "84.00", "102.50", 40f, 11.5f, "95.00,102.50,110.00", older);
        ensureTobacco("4820005000057", "Сигарети Winston Blue",
                "82.00", "100.00", 42f, 11.0f, "94.00,100.00,106.00", older);

        // 6. FAST_FOOD INGREDIENTS
        Ingredient bunLight = ensureIngredient("ING-BUN-01", "Булочка світла (інгр.)", "0.15", "0.20", 4800f, 60, older);
        Ingredient bunDark = ensureIngredient("ING-BUN-DARK", "Булочка чорна (інгр.)", "0.18", "0.24", 3600f, 60, older);

        Ingredient sausAustrian = ensureIngredient("ING-SAUSAGE-01", "Сосиска Австрійська (інгр.)", "0.25", "0.35", 4800f, 80, older);
        Ingredient sausItalian = ensureIngredient("ING-SAUS-IT", "Сосиска Італійська (інгр.)", "0.27", "0.38", 4000f, 80, older);
        Ingredient sausFrench = ensureIngredient("ING-SAUS-FR", "Сосиска Французька (інгр.)", "0.26", "0.36", 4000f, 80, older);
        Ingredient sausBavarian = ensureIngredient("ING-SAUS-BAV", "Сосиска Баварська (інгр.)", "0.28", "0.40", 4000f, 85, older);
        Ingredient sausSwiss = ensureIngredient("ING-SAUS-SW", "Сосиска Швейцарська (інгр.)", "0.30", "0.42", 4000f, 85, older);

        Ingredient coffeeBeans = ensureIngredient("ING-COFFEE-01", "Зерно арабіка (інгр.)", "0.80", "1.20", 3600f, 18, older);
        Ingredient regularMilk = ensureIngredient("ING-MILK-01", "Молоко звичайне (інгр.)", "0.04", "0.06", 12000f, 150, older);
        Ingredient plantMilk = ensureIngredient("ING-MILK-PLANT", "Молоко рослинне (інгр.)", "0.08", "0.12", 8000f, 150, older);
        Ingredient cocoaPowder = ensureIngredient("ING-COCOA-01", "Какао-порошок (інгр.)", "0.45", "0.65", 2000f, 25, older);
        Ingredient iceCubes = ensureIngredient("ING-ICE-01", "Лід харчовий (інгр.)", "0.02", "0.04", 10000f, 100, older);

        Ingredient donutDough = ensureIngredient("ING-DONUT-01", "Пончик заготовка (інгр.)", "0.20", "0.30", 2800f, 70, older);
        Ingredient croissantDough = ensureIngredient("ING-CROIS-01", "Круасан заготовка (інгр.)", "0.24", "0.35", 2400f, 75, older);
        Ingredient muffinDough = ensureIngredient("ING-MUFF-01", "Мафін заготовка (інгр.)", "0.22", "0.32", 2400f, 80, older);

        // 7. FOOD_SERVICE MATRIX — HOT DOGS (5 sausages × 3 sizes × 2 buns)
        Map<String, Ingredient> sausageMap = new LinkedHashMap<>();
        sausageMap.put("Австрійська", sausAustrian);
        sausageMap.put("Італійська", sausItalian);
        sausageMap.put("Французька", sausFrench);
        sausageMap.put("Баварська", sausBavarian);
        sausageMap.put("Швейцарська", sausSwiss);

        String[] sizes = {"L", "XL", "BIG"};
        int[] sizeAdd = {0, 15, 30};
        String[] buns = {"Світла булочка", "Чорна булочка"};
        Ingredient[] bunIngs = {bunLight, bunDark};
        int[] bunAdd = {0, 6};

        int sIdx = 1;
        for (Map.Entry<String, Ingredient> entry : sausageMap.entrySet()) {
            String sausName = entry.getKey();
            Ingredient sausIng = entry.getValue();
            int basePrice = 62 + (sIdx - 1) * 4;
            for (int sz = 0; sz < sizes.length; sz++) {
                for (int b = 0; b < buns.length; b++) {
                    String code = (sIdx == 1 && sz == 0 && b == 0)
                            ? "4820006000016"
                            : String.format("48200061%d%d%d0", sIdx, sz + 1, b + 1);
                    BigDecimal sell = BigDecimal.valueOf(basePrice + sizeAdd[sz] + bunAdd[b]).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal buy = sell.multiply(new BigDecimal("0.45")).setScale(2, RoundingMode.HALF_UP);
                    String fullName = "Хот-дог " + sausName + " " + sizes[sz] + " (" + buns[b] + ")";
                    ensureFoodService(code, fullName, buy, sell,
                            List.of(bunIngs[b], sausIng),
                            "HOT_DOGS", sausName, sizes[sz], buns[b], older);
                }
            }
            sIdx++;
        }

        // 8. FOOD_SERVICE MATRIX — HOT DRINKS (6 drinks × 3 sizes × 2 milks)
        record DrinkSpec(String name, int basePrice, boolean usesMilk, boolean usesCocoa, String legacyLRegularCode) {}
        List<DrinkSpec> hotDrinks = List.of(
                new DrinkSpec("Еспресо", 35, false, false, null),
                new DrinkSpec("Американо", 40, false, false, null),
                new DrinkSpec("Капучино", 52, true, false, null),
                new DrinkSpec("Лате", 55, true, false, "4820006000023"),
                new DrinkSpec("Флет Вайт", 60, true, false, null),
                new DrinkSpec("Какао", 54, true, true, null)
        );
        String[] milks = {"Звичайне молоко", "Рослинне молоко"};
        Ingredient[] milkIngs = {regularMilk, plantMilk};
        int[] milkAdd = {0, 12};

        int dIdx = 1;
        for (DrinkSpec drink : hotDrinks) {
            for (int sz = 0; sz < sizes.length; sz++) {
                for (int m = 0; m < milks.length; m++) {
                    String code = (drink.legacyLRegularCode() != null && sz == 0 && m == 0)
                            ? drink.legacyLRegularCode()
                            : String.format("48200062%d%d%d0", dIdx, sz + 1, m + 1);
                    int addMilk = drink.usesMilk() ? milkAdd[m] : 0;
                    BigDecimal sell = BigDecimal.valueOf(drink.basePrice() + sz * 12 + addMilk).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal buy = sell.multiply(new BigDecimal("0.38")).setScale(2, RoundingMode.HALF_UP);
                    List<Ingredient> ings = new ArrayList<>();
                    if (drink.usesCocoa()) {
                        ings.add(cocoaPowder);
                    } else {
                        ings.add(coffeeBeans);
                    }
                    if (drink.usesMilk()) {
                        ings.add(milkIngs[m]);
                    }
                    String modLabel = drink.usesMilk() ? milks[m] : milks[m];
                    String fullName = drink.name() + " " + sizes[sz] + (drink.usesMilk() ? " (" + milks[m] + ")" : "");
                    ensureFoodService(code, fullName, buy, sell, ings,
                            "HOT_DRINKS", drink.name(), sizes[sz], modLabel, older);
                }
            }
            dIdx++;
        }

        // 9. FOOD_SERVICE MATRIX — COLD DRINKS (4 drinks × 3 sizes × 2 milks)
        List<DrinkSpec> coldDrinks = List.of(
                new DrinkSpec("Айс Лате", 62, true, false, null),
                new DrinkSpec("Айс Капучино", 60, true, false, null),
                new DrinkSpec("Айс Американо", 48, false, false, null),
                new DrinkSpec("Айс Какао", 60, true, true, null)
        );
        int cIdx = 1;
        for (DrinkSpec drink : coldDrinks) {
            for (int sz = 0; sz < sizes.length; sz++) {
                for (int m = 0; m < milks.length; m++) {
                    String code = String.format("48200063%d%d%d0", cIdx, sz + 1, m + 1);
                    int addMilk = drink.usesMilk() ? milkAdd[m] : 0;
                    BigDecimal sell = BigDecimal.valueOf(drink.basePrice() + sz * 12 + addMilk).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal buy = sell.multiply(new BigDecimal("0.38")).setScale(2, RoundingMode.HALF_UP);
                    List<Ingredient> ings = new ArrayList<>();
                    ings.add(iceCubes);
                    if (drink.usesCocoa()) {
                        ings.add(cocoaPowder);
                    } else {
                        ings.add(coffeeBeans);
                    }
                    if (drink.usesMilk()) {
                        ings.add(milkIngs[m]);
                    }
                    String fullName = drink.name() + " " + sizes[sz] + (drink.usesMilk() ? " (" + milks[m] + ")" : "");
                    ensureFoodService(code, fullName, buy, sell, ings,
                            "COLD_DRINKS", drink.name(), sizes[sz], milks[m], older);
                }
            }
            cIdx++;
        }

        // 10. FOOD_SERVICE — DESSERTS
        ensureFoodService("4820006000030", "Пончик Карамельний", new BigDecimal("14.00"), new BigDecimal("38.00"),
                List.of(donutDough), "DESSERTS", "Пончик Карамельний", "STD", null, older);
        ensureFoodService("4820006400011", "Круасан Шоколадний", new BigDecimal("19.00"), new BigDecimal("49.00"),
                List.of(croissantDough), "DESSERTS", "Круасан Шоколадний", "STD", null, older);
        ensureFoodService("4820006400028", "Мафін Чорничний", new BigDecimal("17.00"), new BigDecimal("44.00"),
                List.of(muffinDough), "DESSERTS", "Мафін Чорничний", "STD", null, older);

        return productRepository.findAll();
    }

    private Product ensureProduct(String barcode, Supplier<Product> creator) {
        return productRepository.findByBarcode(barcode).orElseGet(() -> productRepository.save(creator.get()));
    }

    private Ingredient ensureIngredient(String barcode, String name, String purchase, String selling,
                                        float stock, int mass, LocalDateTime updated) {
        return productRepository.findByBarcode(barcode)
                .map(p -> (Ingredient) Hibernate.unproxy(p))
                .orElseGet(() -> ingredientRepository.save(ingredient(barcode, name, purchase, selling, stock, mass, updated)));
    }

    private void ensureTobacco(String barcode, String name, String purchase, String selling,
                               float stock, float exciseDuty, String mrcPrices, LocalDateTime updated) {
        productRepository.findByBarcode(barcode).ifPresentOrElse(existing -> {
            Product unproxied = (Product) Hibernate.unproxy(existing);
            if (unproxied instanceof TobaccoProduct tp && (tp.getMrcPrices() == null || tp.getMrcPrices().isBlank())) {
                tp.setMrcPrices(mrcPrices);
                productRepository.save(tp);
            }
        }, () -> {
            TobaccoProduct tp = tobacco(barcode, name, purchase, selling, stock, exciseDuty, updated);
            tp.setMrcPrices(mrcPrices);
            productRepository.save(tp);
        });
    }

    private void ensureFoodService(String barcode, String name, BigDecimal purchase, BigDecimal selling,
                                   List<Ingredient> ingredients, String menuGroup, String itemVariant,
                                   String portionSize, String modifierLabel, LocalDateTime updated) {
        productRepository.findByBarcode(barcode).ifPresentOrElse(existing -> {
            Product unproxied = (Product) Hibernate.unproxy(existing);
            if (unproxied instanceof FoodServiceProduct fsp && fsp.getMenuGroup() == null) {
                fsp.setMenuGroup(menuGroup);
                fsp.setItemVariant(itemVariant);
                fsp.setPortionSize(portionSize);
                fsp.setModifierLabel(modifierLabel);
                productRepository.save(fsp);
            }
        }, () -> {
            FoodServiceProduct p = new FoodServiceProduct();
            fillBase(p, barcode, name, ProductCategory.FAST_FOOD,
                    purchase.toPlainString(), selling.toPlainString(), 0f, UnitOfMeasure.PCS, updated);
            p.setIngredientList(new ArrayList<>(ingredients));
            p.setMenuGroup(menuGroup);
            p.setItemVariant(itemVariant);
            p.setPortionSize(portionSize);
            p.setModifierLabel(modifierLabel);
            productRepository.save(p);
        });
    }

    private Warehouse seedWarehouse(List<Product> products) {
        Warehouse warehouse = warehouseRepository.findAll().stream().findFirst().orElseGet(() -> {
            Warehouse w = new Warehouse();
            w.setProducts(new ArrayList<>(products));
            return warehouseRepository.save(w);
        });
        Set<Long> existingIds = new LinkedHashSet<>();
        for (Product p : warehouse.getProducts()) {
            existingIds.add(p.getId());
        }
        boolean added = false;
        for (Product p : products) {
            if (!existingIds.contains(p.getId())) {
                warehouse.getProducts().add(p);
                added = true;
            }
        }
        return added ? warehouseRepository.save(warehouse) : warehouse;
    }

    private void seedSuppliers(List<Product> allProducts) {
        List<Product> unproxied = allProducts.stream()
                .map(p -> (Product) Hibernate.unproxy(p))
                .filter(p -> !(p instanceof FoodServiceProduct))
                .toList();

        List<Product> dairyAssortment = unproxied.stream()
                .filter(p -> p.getCategory() == ProductCategory.DAIRY
                        || "ING-MILK-01".equals(p.getBarcode())
                        || "ING-MILK-PLANT".equals(p.getBarcode()))
                .toList();

        List<Product> alcoTobaccoAssortment = unproxied.stream()
                .filter(p -> p.getCategory() == ProductCategory.ALCOHOL || p.getCategory() == ProductCategory.TABACCO)
                .toList();

        List<Product> gastroAssortment = unproxied.stream()
                .filter(p -> p.getCategory() == ProductCategory.MEAT
                        || p.getCategory() == ProductCategory.SNACKS
                        || (p.getCategory() == ProductCategory.FAST_FOOD
                        && !"ING-MILK-01".equals(p.getBarcode())
                        && !"ING-MILK-PLANT".equals(p.getBarcode())))
                .toList();

        List<com.accountingsystem.warehouse.domain.Supplier> existing = supplierRepository.findAll();

        com.accountingsystem.warehouse.domain.Supplier dairySupplier = findOrCreateSupplier(existing, "ТОВ Молочний Світ",
                "м. Київ, вул. Промислова, 14", "34567890", "+380442221100");
        syncSupplierAssortment(dairySupplier, dairyAssortment);

        com.accountingsystem.warehouse.domain.Supplier alcoSupplier = findOrCreateSupplier(existing, "ТД Напої та Тютюн",
                "м. Львів, вул. Городоцька, 210", "41234567", "+380322998877");
        syncSupplierAssortment(alcoSupplier, alcoTobaccoAssortment);

        com.accountingsystem.warehouse.domain.Supplier gastroSupplier = findOrCreateSupplier(existing, "ТОВ ГастроПостач",
                "м. Київ, вул. Логістична, 8", "39876543", "+380443334455");
        syncSupplierAssortment(gastroSupplier, gastroAssortment);
    }

    private void syncSupplierAssortment(com.accountingsystem.warehouse.domain.Supplier supplier, List<Product> assortment) {
        Set<Long> currentIds = new LinkedHashSet<>();
        for (Product p : supplier.getSuppliedProducts()) {
            currentIds.add(p.getId());
        }
        boolean changed = false;
        for (Product p : assortment) {
            if (!currentIds.contains(p.getId())) {
                supplier.getSuppliedProducts().add(p);
                changed = true;
            }
        }
        if (changed) {
            supplierRepository.save(supplier);
        }
    }

    private com.accountingsystem.warehouse.domain.Supplier findOrCreateSupplier(
            List<com.accountingsystem.warehouse.domain.Supplier> existing, String name, String address, String edrpou, String phone) {
        return existing.stream()
                .filter(s -> name.equals(s.getName()) || edrpou.equals(s.getEdrpou()))
                .findFirst()
                .orElseGet(() -> {
                    com.accountingsystem.warehouse.domain.Supplier s = new com.accountingsystem.warehouse.domain.Supplier();
                    s.setName(name);
                    s.setAddress(address);
                    s.setEdrpou(edrpou);
                    s.setPhone(phone);
                    return supplierRepository.save(s);
                });
    }

    private void seedIncomingTransfer(Employee admin, Warehouse warehouse, List<Product> products) {
        if (stockTransferRepository.count() > 0 || products.size() < 5) {
            return;
        }
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceStoreId(2);
        transfer.setTargetStoreId(1);
        transfer.setSentItems(new ArrayList<>(List.of(
                new StockItem(products.get(0), 12f),
                new StockItem(products.get(4), 10f)
        )));
        transfer.setTransferStatus(TransferStatus.IN_TRANSIT);
        transfer.setAuthor(admin);
        transfer.setDateTime(LocalDateTime.now().minusHours(1));
        transfer.setStatus(DocumentStatus.APPROVED);
        transfer.setWarehouse(warehouse);
        stockTransferRepository.save(transfer);
    }

    private static RegularProduct regular(String barcode, String name, ProductCategory category,
                                          String purchase, String selling, float stock, UnitOfMeasure uom, LocalDateTime updated) {
        RegularProduct p = new RegularProduct();
        fillBase(p, barcode, name, category, purchase, selling, stock, uom, updated);
        return p;
    }

    private static LooseProduct loose(String barcode, String name, ProductCategory category,
                                      String purchase, String selling, float stock, float mass, LocalDateTime updated) {
        LooseProduct p = new LooseProduct();
        fillBase(p, barcode, name, category, purchase, selling, stock, UnitOfMeasure.KG, updated);
        p.setMass(mass);
        return p;
    }

    private static AlcoProduct alco(String barcode, String name, String purchase, String selling,
                                    float stock, String excise, LocalDateTime updated) {
        AlcoProduct p = new AlcoProduct();
        fillBase(p, barcode, name, ProductCategory.ALCOHOL, purchase, selling, stock, UnitOfMeasure.PCS, updated);
        p.setExcise(excise);
        return p;
    }

    private static TobaccoProduct tobacco(String barcode, String name, String purchase, String selling,
                                          float stock, float exciseDuty, LocalDateTime updated) {
        TobaccoProduct p = new TobaccoProduct();
        fillBase(p, barcode, name, ProductCategory.TABACCO, purchase, selling, stock, UnitOfMeasure.PCS, updated);
        p.setExciseDuty(exciseDuty);
        return p;
    }

    private static Ingredient ingredient(String barcode, String name, String purchase, String selling,
                                         float stock, int mass, LocalDateTime updated) {
        Ingredient i = new Ingredient();
        fillBase(i, barcode, name, ProductCategory.FAST_FOOD, purchase, selling, stock, UnitOfMeasure.G, updated);
        i.setMass(mass);
        return i;
    }

    private static void fillBase(Product p, String barcode, String name, ProductCategory category,
                                 String purchase, String selling, float stock, UnitOfMeasure uom, LocalDateTime updated) {
        p.setBarcode(barcode);
        p.setName(name);
        p.setCategory(category);
        p.setPurchasePrice(new BigDecimal(purchase));
        p.setSellingPrice(new BigDecimal(selling));
        p.setStockQuantity(stock);
        p.setUnitOfMeasure(uom);
        p.setPriceLastUpdated(updated);
    }
}
