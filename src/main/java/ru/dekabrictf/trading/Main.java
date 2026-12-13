package ru.dekabrictf.trading;

public class Main {
	    public static void main(String[] args) {
	        Application app = new Application();
	        Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
	        app.start();
	    }
}