/*******************************************************************************
 * This file is part of PapyrQ, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2025-2026 Aizistral <https://github.com/Aizistral>
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 *******************************************************************************/
package com.aizistral.papyrq;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class StandardLogger {
	private final Logger logger;

	public StandardLogger(String name) {
		this.logger = LoggerFactory.getLogger(name);
	}

	public void error(String error) {
		this.logger.error(error);
	}

	public void error(String error, Object... args) {
		this.logger.error(String.format(error, args));
	}

	public void log(String log) {
		this.logger.info(log);
	}

	public void log(String log, Object... args) {
		this.logger.info(String.format(log, args));
	}

	public void debug(String log) {
		this.logger.debug(log);
	}

	public void debug(String log, Object... args) {
		this.logger.debug(String.format(log, args));
	}

	public void error(String error, Throwable ex) {
		this.logger.error(error, ex);
	}

	public void error(String error, Throwable ex, Object... args) {
		this.logger.error(error, ex);
	}

}
