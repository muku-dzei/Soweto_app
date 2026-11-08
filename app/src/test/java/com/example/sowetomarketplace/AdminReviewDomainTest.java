package com.example.sowetomarketplace;

import static org.junit.Assert.*;

import androidx.room.Room;
import com.example.sowetomarketplace.auth.PasswordHasher;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk = 34)
public class AdminReviewDomainTest {
    private AppDatabase db;

    @Before public void setup() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase.class)
                .allowMainThreadQueries().build();
        UserSession.get().logout();
    }
    @After public void close() { UserSession.get().logout(); db.close(); }

    @Test public void firstAdminSetupCreatesHashedAccountAndCannotBeRepeated() throws Exception {
        AdminRepository repository = new AdminRepository(db);
        RepositoryResult<AccountEntity> first = await(callback -> repository.setupFirstAdmin(
                " Admin@Example.com ", "local-admin-pass", "Administrator", callback));
        assertTrue(first.message, first.isSuccess());
        assertEquals("ADMIN", first.value.role);
        assertEquals("admin@example.com", first.value.normalizedEmail);
        assertNotEquals("local-admin-pass", first.value.passwordHash);
        assertTrue(new PasswordHasher().verify("local-admin-pass", first.value.passwordSalt, first.value.passwordHash));
        RepositoryResult<AccountEntity> second = await(callback -> repository.setupFirstAdmin(
                "other@example.com", "another-admin-pass", "Other", callback));
        assertFalse(second.isSuccess());
    }

    @Test public void customerCannotVerifySellerOrManageCategoriesAndAdminCan() throws Exception {
        AccountEntity seller = account("seller", "SELLER");
        AccountEntity buyer = account("buyer", "CUSTOMER");
        AccountEntity admin = account("admin", "ADMIN");
        AdminRepository repository = new AdminRepository(db);
        UserSession.get().authenticate(buyer);
        RepositoryResult<Boolean> denied = await(callback -> repository.setVerified(seller.accountId, true, callback));
        assertFalse(denied.isSuccess());
        assertFalse(db.accountDao().byId(seller.accountId).verified);
        RepositoryResult<CategoryEntity> deniedCategory = await(callback -> repository.addCategory("Food", callback));
        assertFalse(deniedCategory.isSuccess());
        UserSession.get().authenticate(admin);
        RepositoryResult<Boolean> accepted = await(callback -> repository.setVerified(seller.accountId, true, callback));
        assertTrue(accepted.message, accepted.isSuccess());
        assertTrue(db.accountDao().byId(seller.accountId).verified);
        RepositoryResult<Boolean> wrongRole = await(callback -> repository.setVerified(buyer.accountId, true, callback));
        assertFalse(wrongRole.isSuccess());
        RepositoryResult<CategoryEntity> category = await(callback -> repository.addCategory("  Produce  ", callback));
        assertTrue(category.message, category.isSuccess());
        assertEquals("Produce", category.value.name);
        RepositoryResult<CategoryEntity> duplicate = await(callback -> repository.addCategory("produce", callback));
        assertFalse(duplicate.isSuccess());
        RepositoryResult<Boolean> deleted = await(callback -> repository.deleteCategory(category.value.categoryId, callback));
        assertTrue(deleted.isSuccess());
        assertNull(db.categoryDao().byName("Produce"));
        assertEquals(3, db.activityEventDao().allSync().size());
    }

    @Test public void reviewRequiresOwnCompletedPurchaseAndOneReviewPerProduct() throws Exception {
        AccountEntity buyer = account("buyer", "CUSTOMER");
        AccountEntity other = account("other", "CUSTOMER");
        account("seller", "SELLER");
        db.orderDao().insert(new DemoOrderEntity("order", buyer.accountId, "PICKUP", null, "", "SIMULATED",
                1000, 0, 1000, 1, 1, "PLACED"));
        db.orderDao().insertItems(java.util.Collections.singletonList(new OrderItemEntity("item", "order", "product",
                "seller", "Maize", 1000, 1, "PLACED")));
        ReviewRepository repository = new ReviewRepository(db);
        UserSession.get().authenticate(buyer);
        RepositoryResult<ReviewEntity> early = await(callback -> repository.submit("item", 5, "Good", callback));
        assertFalse(early.isSuccess());
        db.orderDao().updateVendorStatus("seller", "item", "COMPLETED");
        UserSession.get().authenticate(other);
        RepositoryResult<ReviewEntity> stolen = await(callback -> repository.submit("item", 5, "Good", callback));
        assertFalse(stolen.isSuccess());
        UserSession.get().authenticate(buyer);
        RepositoryResult<ReviewEntity> invalidRating = await(callback -> repository.submit("item", 6, "Good", callback));
        assertFalse(invalidRating.isSuccess());
        RepositoryResult<ReviewEntity> accepted = await(callback -> repository.submit("item", 4, "  Fresh maize  ", callback));
        assertTrue(accepted.message, accepted.isSuccess());
        assertEquals("buyer", accepted.value.customerAccountId);
        assertEquals("product", accepted.value.productId);
        assertEquals("seller", accepted.value.vendorAccountId);
        assertEquals("Fresh maize", accepted.value.comment);
        db.orderDao().insertItems(java.util.Collections.singletonList(new OrderItemEntity("item2", "order", "product",
                "seller", "Maize", 1000, 1, "COMPLETED")));
        RepositoryResult<ReviewEntity> duplicate = await(callback -> repository.submit("item2", 5, "Again", callback));
        assertFalse(duplicate.isSuccess());
        assertEquals(1, db.reviewDao().allSync().size());
    }

    @Test public void adminFeedsClearWhenAccountChangesWithoutDatabaseMutation() throws Exception {
        AccountEntity admin = account("admin", "ADMIN");
        AccountEntity buyer = account("buyer", "CUSTOMER");
        UserSession.get().authenticate(admin);
        AdminRepository repository = new AdminRepository(db);
        androidx.lifecycle.LiveData<java.util.List<AccountEntity>> accounts = repository.accounts();
        androidx.lifecycle.Observer<java.util.List<AccountEntity>> observer = rows -> {};
        accounts.observeForever(observer);
        try {
            awaitValue(() -> accounts.getValue() != null && accounts.getValue().size() == 2);
            UserSession.get().authenticate(buyer);
            awaitValue(() -> accounts.getValue() != null && accounts.getValue().isEmpty());
        } finally { accounts.removeObserver(observer); }
    }

    private void awaitValue(java.util.function.BooleanSupplier ready) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!ready.getAsBoolean() && System.nanoTime() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Thread.sleep(10);
        }
        assertTrue("Expected live data to follow the current account", ready.getAsBoolean());
    }

    private AccountEntity account(String id, String role) {
        AccountEntity account = new AccountEntity(id, id + "@example.com", id, role,
                "SELLER".equals(role) ? id + " Store" : null, "", "", 1);
        db.accountDao().insert(account);
        return account;
    }

    private interface Operation<T> { void run(Consumer<RepositoryResult<T>> callback); }
    private <T> RepositoryResult<T> await(Operation<T> operation) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<RepositoryResult<T>> result = new AtomicReference<>();
        operation.run(value -> { result.set(value); latch.countDown(); });
        assertTrue("Repository did not complete", latch.await(10, TimeUnit.SECONDS));
        return result.get();
    }
}
