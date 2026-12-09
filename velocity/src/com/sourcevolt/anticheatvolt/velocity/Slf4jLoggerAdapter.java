package com.sourcevolt.anticheatvolt.velocity;

import org.slf4j.Logger;

import com.sourcevolt.anticheatvolt.universal.logger.LoggerAdapter;

public class Slf4jLoggerAdapter implements LoggerAdapter {
	
	private final Logger logger;
	
	public Slf4jLoggerAdapter(Logger logger) {
		this.logger = logger;
	}
	
	@Override
	public void info(String msg) {
		logger.info(msg);
	}
	
	@Override
	public void warn(String msg) {
		logger.warn(msg);
	}
	
	@Override
	public void error(String msg) {
		logger.error(msg);
	}

	@Override
	public void printError(String message, Throwable e) {
		logger.error(message, e);
	}
}
