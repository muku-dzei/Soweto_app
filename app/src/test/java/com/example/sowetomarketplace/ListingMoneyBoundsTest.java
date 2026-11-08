package com.example.sowetomarketplace;
import static org.junit.Assert.*;
import com.example.sowetomarketplace.ui.listing.ListingValidator;
import org.junit.Test;
public class ListingMoneyBoundsTest {
 @Test public void unrepresentableMarketPriceIsRejected(){assertFalse(new ListingValidator().validate("Rice","1e100","2",true,true).valid);}
 @Test public void subCentPricesAreRejected(){assertFalse(new ListingValidator().validate("Rice","0.001","2",true,true).valid);}
 @Test public void stockUsesTheSameBoundAsTheServer(){assertFalse(new ListingValidator().validate("Rice","20","1000001",true,true).valid);}
}
