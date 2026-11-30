package com.corebanking.api.repository;
import java.math.BigDecimal;

public interface HighestBalanceResponse {

	String getFullName();
	String getBranchName();
	BigDecimal getBalance();
}
