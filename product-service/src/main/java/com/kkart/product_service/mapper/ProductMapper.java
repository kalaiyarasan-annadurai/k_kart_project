package com.kkart.product_service.mapper;

import java.util.List;

import org.mapstruct.Mapper;

import com.kkart.product_service.dto.response.ProductResponse;
import com.kkart.product_service.entity.Product;

@Mapper(componentModel = "spring")
public interface ProductMapper {

    ProductResponse toResponse(Product product);
    List<ProductResponse> toResponseList(List<Product> products);

}