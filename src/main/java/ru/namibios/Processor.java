package ru.namibios;

public interface Processor {
    Integer request(HttpService httpService, byte[] bytes);
}