package org.example.transactionmanager.api.mapper;

import org.example.transactionmanager.api.dto.TransactionPartResponse;
import org.example.transactionmanager.api.dto.TransactionResponse;
import org.example.transactionmanager.domain.Transaction;
import org.example.transactionmanager.domain.TransactionPart;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TransactionMapper {

    TransactionResponse toResponse(Transaction transaction);

    TransactionPartResponse toPartResponse(TransactionPart part);
}
