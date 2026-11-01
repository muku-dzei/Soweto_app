package com.example.sowetomarketplace.ui.listing;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class ListingDraftViewModel extends ViewModel {
    public final MutableLiveData<String> title = new MutableLiveData<>("");
    public final MutableLiveData<String> description = new MutableLiveData<>("");
    public final MutableLiveData<String> category = new MutableLiveData<>("Home & Decor");
    public final MutableLiveData<String> price = new MutableLiveData<>("");
    public final MutableLiveData<Integer> stock = new MutableLiveData<>(1);
    public final MutableLiveData<Boolean> pickup = new MutableLiveData<>(true);
    public final MutableLiveData<Boolean> delivery = new MutableLiveData<>(false);
    public final MutableLiveData<String> imageUri = new MutableLiveData<>("");
    public final MutableLiveData<String> listingId = new MutableLiveData<>("");
}
