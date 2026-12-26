package ru.namibios;

public interface Processor {
    HttpService.UploadResult request(HttpService httpService, byte[] bytes);
}