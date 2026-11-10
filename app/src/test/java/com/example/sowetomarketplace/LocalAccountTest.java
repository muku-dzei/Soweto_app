package com.example.sowetomarketplace;

import static org.junit.Assert.*;

import androidx.room.Room;
import com.example.sowetomarketplace.auth.AccountValidator;
import com.example.sowetomarketplace.auth.PasswordHasher;
import com.example.sowetomarketplace.data.local.AccountEntity;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.AccountRepository;
import com.example.sowetomarketplace.data.repo.RepositoryResult;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk = 24)
public class LocalAccountTest {
    private AppDatabase db;
    private AccountRepository repository;

    @Before public void setup() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase.class).build();
        repository = new AccountRepository(db);
    }
    @After public void close() { db.close(); }

    @Test public void passwordHashUsesUniqueSaltAndVerifiesOnMinimumApi() {
        PasswordHasher hasher = new PasswordHasher();
        PasswordHasher.Hash first = hasher.create("market-pass-1");
        PasswordHasher.Hash second = hasher.create("market-pass-1");
        assertNotEquals(first.saltBase64, second.saltBase64);
        assertNotEquals("market-pass-1", first.hashBase64);
        assertTrue(hasher.verify("market-pass-1", first.saltBase64, first.hashBase64));
        assertFalse(hasher.verify("wrong-pass", first.saltBase64, first.hashBase64));
    }

    @Test public void accountValidatorNormalizesAndRejectsWeakRegistration() {
        assertEquals("buyer@example.com", AccountValidator.normalizeEmail(" Buyer@Example.COM "));
        assertNotNull(AccountValidator.validate("bad", "short", "Name", UserSession.UserRole.CUSTOMER, null));
        assertNotNull(AccountValidator.validate("seller@example.com", "long-enough", "Seller", UserSession.UserRole.SELLER, ""));
        assertNull(AccountValidator.validate("seller@example.com", "long-enough", "Seller", UserSession.UserRole.SELLER, "Soweto Crafts"));
    }

    @Test public void sameEmailCanRegisterAndSignInAsBothRoles() throws Exception {
        RepositoryResult<AccountEntity> created = await(callback -> repository.register(
                UserSession.UserRole.CUSTOMER, " Buyer@Example.COM ", "market-pass-1", "Thandi", null, callback));
        assertTrue(created.isSuccess());
        assertEquals("buyer@example.com", created.value.normalizedEmail);

        RepositoryResult<AccountEntity> vendor = await(callback -> repository.register(
                UserSession.UserRole.SELLER, "buyer@example.com", "market-pass-2", "Vendor", "Store", callback));
        assertTrue(vendor.message, vendor.isSuccess());
        assertNotEquals(created.value.accountId, vendor.value.accountId);
        assertEquals(created.value.accountId, await(callback -> repository.signIn(
                UserSession.UserRole.CUSTOMER, "buyer@example.com", "market-pass-1", callback)).value.accountId);
        assertEquals(vendor.value.accountId, await(callback -> repository.signIn(
                UserSession.UserRole.SELLER, "buyer@example.com", "market-pass-2", callback)).value.accountId);
        assertEquals(RepositoryResult.Code.DUPLICATE_EMAIL, await(callback -> repository.register(
                UserSession.UserRole.SELLER, "Buyer@Example.com", "market-pass-3", "Other", "Store", callback)).code);

        RepositoryResult<AccountEntity> wrongPassword = await(callback -> repository.signIn(
                UserSession.UserRole.CUSTOMER, "buyer@example.com", "not-the-password", callback));
        assertEquals(RepositoryResult.Code.INVALID_CREDENTIALS, wrongPassword.code);
    }

    private interface Operation { void run(AccountRepository.Callback callback); }
    private RepositoryResult<AccountEntity> await(Operation operation) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<RepositoryResult<AccountEntity>> result = new AtomicReference<>();
        operation.run(value -> { result.set(value); latch.countDown(); });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        return result.get();
    }
}
