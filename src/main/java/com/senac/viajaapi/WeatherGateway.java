package com.senac.viajaapi;
public interface WeatherGateway {
    TripResourcesController.WeatherView forecast(double latitude,double longitude);
}
