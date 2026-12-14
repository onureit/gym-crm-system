package kz.olzhas.service;

public record Registration<T>(T profile, String password) {

    @Override
    public String toString() {
        return "Registration[profile=" + profile + ", password=****]";
    }
}
