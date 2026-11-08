package com.example.sowetomarketplace.data.remote;

import com.example.sowetomarketplace.data.model.UserSession;

/** Captured when a user initiates an operation, not when a queued worker eventually runs. */
public final class OperationIdentity {
    public final String origin, token, accountId;
    public final UserSession.UserRole role;
    public final boolean authenticated, shared;
    private OperationIdentity(){UserSession user=UserSession.get();origin=RemoteConfig.baseUrl();token=RemoteConfig.token();shared=RemoteConfig.enabled();accountId=user.getAccountId();role=user.getRole();authenticated=user.isAuthenticated();}
    public static OperationIdentity capture(){return new OperationIdentity();}
    public void requireCurrent(){
        UserSession now=UserSession.get();
        if(shared!=RemoteConfig.enabled()||!origin.equals(RemoteConfig.baseUrl())||!token.equals(RemoteConfig.token())
                ||authenticated!=now.isAuthenticated()||!accountId.equals(now.getAccountId())||role!=now.getRole())
            throw new RemoteApi.Failure(401,"Your account or market changed. Start this operation again.");
    }
    public void requireActor(String expected,UserSession.UserRole expectedRole){
        requireCurrent();if(!authenticated||role!=expectedRole||!accountId.equals(expected))throw new RemoteApi.Failure(403,"Sign in with the account that started this operation");
    }
    public RemoteApi api(){return new RemoteApi(origin,token);}
}
