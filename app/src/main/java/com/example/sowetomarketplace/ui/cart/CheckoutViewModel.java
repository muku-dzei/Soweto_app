package com.example.sowetomarketplace.ui.cart;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.repo.*;
import java.util.UUID;

/** Keeps submission/idempotency state alive across rotation. */
public class CheckoutViewModel extends ViewModel {
    private final MutableLiveData<RepositoryResult<DemoOrderEntity>> result=new MutableLiveData<>();
    private final MutableLiveData<Boolean> busy=new MutableLiveData<>(false);
    public String requestId=UUID.randomUUID().toString();
    public LiveData<RepositoryResult<DemoOrderEntity>> result(){return result;}
    public LiveData<Boolean> busy(){return busy;}
    public void submit(AppDatabase db,CheckoutRepository.Request request){
        if(Boolean.TRUE.equals(busy.getValue()))return;
        busy.setValue(true);request.requestId=requestId;
        new CheckoutRepository(db).placeOrder(request,value->{result.postValue(value);busy.postValue(false);});
    }
    public void consume(){result.setValue(null);}
}
