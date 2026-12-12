package com.onlinebanking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for adding a saved beneficiary.
 */
public class BeneficiaryRequest {

    @NotBlank(message = "Beneficiary name is required")
    @Size(max = 100)
    private String beneficiaryName;

    @NotBlank(message = "Account number is required")
    @Size(min = 6, max = 20)
    private String accountNumber;

    @Size(max = 100)
    private String bankName = "Online Banking System";

    @Size(max = 20)
    private String ifscCode = "OBS0001001";

    @Size(max = 50)
    private String nickname;

    public String getBeneficiaryName() {
        return beneficiaryName;
    }

    public void setBeneficiaryName(String beneficiaryName) {
        this.beneficiaryName = beneficiaryName;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String getBankName() {
        return bankName;
    }

    public void setBankName(String bankName) {
        this.bankName = bankName;
    }

    public String getIfscCode() {
        return ifscCode;
    }

    public void setIfscCode(String ifscCode) {
        this.ifscCode = ifscCode;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }
}
