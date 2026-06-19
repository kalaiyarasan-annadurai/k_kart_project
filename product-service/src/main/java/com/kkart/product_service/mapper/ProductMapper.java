package com.kkart.product_service.mapper;

import org.mapstruct.Mapper;

import com.kkart.product_service.dto.response.ProductResponse;
import com.kkart.product_service.entity.Product;

@Mapper(componentModel = "spring")
public interface ProductMapper {

    ProductResponse toResponse(Product product);
}