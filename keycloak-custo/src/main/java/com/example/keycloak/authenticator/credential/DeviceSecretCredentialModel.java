package com.example.keycloak.authenticator.credential;

import java.io.IOException;

import org.keycloak.common.util.Time;
import org.keycloak.credential.CredentialModel;
import org.keycloak.util.JsonSerialization;

import com.example.keycloak.authenticator.credential.dto.DeviceSecretCredentialData;
import com.example.keycloak.authenticator.credential.dto.DeviceSecretSecretData;

public class DeviceSecretCredentialModel extends CredentialModel {
    public static final String TYPE = "DEVICE_SECRET";

    private final DeviceSecretCredentialData credentialData;
    private final DeviceSecretSecretData secretData;

     private DeviceSecretCredentialModel(DeviceSecretCredentialData credentialData, DeviceSecretSecretData secretData) {
        this.credentialData = credentialData;
        this.secretData = secretData;
    } 

     private DeviceSecretCredentialModel(String deviceId, String deviceName, String deviceSecret) {
        credentialData = new DeviceSecretCredentialData(deviceName, deviceId);
        secretData = new DeviceSecretSecretData(deviceSecret);
    } 
    
    public static DeviceSecretCredentialModel createFromCredentialModel(CredentialModel credentialModel) {
        try {
            DeviceSecretCredentialData credentialData = JsonSerialization.readValue(credentialModel.getCredentialData(), DeviceSecretCredentialData.class);
            DeviceSecretSecretData secretData = JsonSerialization.readValue(credentialModel.getSecretData(), DeviceSecretSecretData.class);
            DeviceSecretCredentialModel deviceSecretCredentialModel = new DeviceSecretCredentialModel(credentialData, secretData);
            deviceSecretCredentialModel.setUserLabel(credentialModel.getUserLabel());
            deviceSecretCredentialModel.setCreatedDate(credentialModel.getCreatedDate());
            deviceSecretCredentialModel.setType(TYPE);
            deviceSecretCredentialModel.setId(credentialModel.getId());
            deviceSecretCredentialModel.setSecretData(credentialModel.getSecretData());
            deviceSecretCredentialModel.setCredentialData(credentialModel.getCredentialData());
            return deviceSecretCredentialModel;
        } catch(IOException e) {
            throw new RuntimeException(e);
        }
    }
    
    public static DeviceSecretCredentialModel createDeviceSecret( String deviceId, String deviceName, String deviceSecret) {
        DeviceSecretCredentialModel credentialModel = new DeviceSecretCredentialModel(deviceId, deviceName, deviceSecret);
        credentialModel.fillCredentialModelFields();
        return credentialModel;
    }

    private void fillCredentialModelFields(){
        try {
            setCredentialData(JsonSerialization.writeValueAsString(credentialData));
            setSecretData(JsonSerialization.writeValueAsString(secretData));
            setType(TYPE);
            setCreatedDate(Time.currentTimeMillis());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

      public DeviceSecretCredentialData getDeviceSecretCredentialData() {
        return credentialData;
    }

    public DeviceSecretSecretData getDeviceSecretSecretData() {
        return secretData;
    }

}

