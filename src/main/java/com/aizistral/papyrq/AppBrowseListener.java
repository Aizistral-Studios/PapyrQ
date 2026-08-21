/*******************************************************************************
 * This file is part of PapyrQ, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2025 Aizistral <https://github.com/Aizistral>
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

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.IOException;
import java.nio.file.Paths;
import java.util.Objects;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileFilter;

import org.apache.commons.io.FilenameUtils;

import lombok.SneakyThrows;

public class AppBrowseListener implements ActionListener {
	private AppWindow parent;
	private Type type;
	private JFileChooser fileChooser;

	@SneakyThrows
	public AppBrowseListener(AppWindow parent, Type type) {
		this.parent = parent;
		this.type = type;
		this.fileChooser = new JFileChooser();
		this.fileChooser.setFileHidingEnabled(false);

		File currentDir = Paths.get("./").toFile().getCanonicalFile();

		while (!currentDir.isDirectory()) {
			currentDir = currentDir.getParentFile();
		}

		this.fileChooser.setCurrentDirectory(currentDir);
	}

	private void updateSelectionConstraints() {
		if (this.type == Type.ENCODE_OUTPUT) {
			this.fileChooser.setFileFilter(new FileFilter() {
				@Override
				public String getDescription() {
					return ".pdf file";
				}

				@Override
				public boolean accept(File file) {
					return Objects.equals(FilenameUtils.getExtension(file.getPath()).toLowerCase(), "pdf");
				}
			});
		} else if (this.type == Type.DECODE_INPUT) {
			boolean images = this.parent.imageModeCheckbox.isSelected();

			if (images) {
				this.fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
				this.fileChooser.setFileFilter(new FileFilter() {
					@Override
					public String getDescription() {
						return "Directory";
					}

					@Override
					public boolean accept(File file) {
						return true;
					}
				});
			} else {
				this.fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
				this.fileChooser.setFileFilter(new FileFilter() {
					@Override
					public String getDescription() {
						return ".json file";
					}

					@Override
					public boolean accept(File file) {
						return Objects.equals(FilenameUtils.getExtension(file.getPath()).toLowerCase(), "json");
					}
				});
			}
		}
	}

	@Override
	public void actionPerformed(ActionEvent event) {
		this.updateSelectionConstraints();

		int returnState;

		if (this.type == Type.ENCODE_INPUT || this.type == Type.DECODE_INPUT) {
			returnState = this.fileChooser.showOpenDialog(this.parent.frmPapyrQ);
		} else if (this.type == Type.ENCODE_OUTPUT || this.type == Type.DECODE_OUTPUT) {
			returnState = this.fileChooser.showSaveDialog(this.parent.frmPapyrQ);
		} else
			return;

		if (returnState == JFileChooser.APPROVE_OPTION) {
			File file = this.fileChooser.getSelectedFile();
			String path = null;

			try {
				path = file.getCanonicalPath();
			} catch (IOException ex) {
				path = file.getAbsolutePath();
			}

			if (this.type == Type.ENCODE_INPUT) {
				this.parent.encodeInputField.setText(path);

				String output = FilenameUtils.removeExtension(path) + "_encoded.pdf";
				this.parent.encodeOutputField.setText(output);
			} else if (this.type == Type.ENCODE_OUTPUT) {
				this.parent.encodeOutputField.setText(path);
			} else if (this.type == Type.DECODE_INPUT) {
				this.parent.decodeInputField.setText(path);
			} else if (this.type == Type.DECODE_OUTPUT) {
				this.parent.decodeOutputField.setText(path);
			}
		}
	}

	public static enum Type {
		ENCODE_INPUT, ENCODE_OUTPUT, DECODE_INPUT, DECODE_OUTPUT;
	}

}

