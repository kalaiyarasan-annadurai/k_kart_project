package com.kkart.product_service.mapper;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.kkart.product_service.dto.response.ProductResponse;
import com.kkart.product_service.entity.Product;

@Mapper(componentModel = "spring")
public interface ProductMapper {

    @Mapping(target = "averageRating", ignore = true)
    @Mapping(target = "reviewCount", ignore = true)
    ProductResponse toResponse(Product product);
    List<ProductResponse> toResponseList(List<Product> products);

}