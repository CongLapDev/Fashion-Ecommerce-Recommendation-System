package com.conglapdev.fashionecommerce.catalog.service;
import org.springframework.web.multipart.MultipartFile;
public interface ImageStorage {StoredImage upload(MultipartFile file);void delete(String publicId);}
