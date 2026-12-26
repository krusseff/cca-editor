package com.university.cca.util;

import java.awt.Dimension;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import com.university.cca.constants.Constants;
import com.university.cca.frames.AppMainFrame;

/**
 * Utility methods related to the generate CCA file functionality of the application.
 * 
 * @author Konstantin Rusev
 * @version 1.0
 */
public class GenerateCCAUtil {

	private static final String SUCCESS_DIALOG_TITLE = "Successful CCA Generation";
	private static final String ERROR_DIALOG_TITLE   = "CCA Generation Error";
	private static final String WARNING_DIALOG_TITLE = "Problems in the Ambients and Messages";
	private static final Dimension WARNING_DIALOG_SIZE = new Dimension(620, 260);

	private GenerateCCAUtil() {
		// Prevent creating an object of type GenerateCCAUtil class
	}
	
	/**
	 * Method that shows a success dialog if the CCA file is generated successfully.
	 */
	public static void createSuccessDialog(AppMainFrame parentFrame) {
		JOptionPane.showMessageDialog(
			parentFrame,
			"The CCA file is generated successfully! \n" +
			"The file could be found at: " + Constants.AMBIENTS_CCA_FILE_PATH + " \n",
			SUCCESS_DIALOG_TITLE,
            JOptionPane.INFORMATION_MESSAGE
		);
	}
	
	/**
	 * Method that shows an error dialog if there is an error related to the CCA file generation.
	 */
	public static void createErrorDialog(AppMainFrame parentFrame) {
		JOptionPane.showMessageDialog(
			parentFrame,
			"The CCA file is NOT generated! \n" +
			"An error occurred during the generation of the CCA file! \n" +
			"Please, contact the CCA Editor Team for more information! \n",
			ERROR_DIALOG_TITLE,
            JOptionPane.ERROR_MESSAGE
		);
	}
	
	/**
	 * Method that shows the problems found before the generation and asks whether to generate anyway.
	 * 
	 * @return <code>true</code> if the CCA file should be generated
	 */
	public static boolean confirmGenerationWithWarnings(AppMainFrame parentFrame, List<String> warnings) {
		JTextArea textArea = new JTextArea(
			"The generated model may fail, or lose or mix up messages:\n\n- " + String.join("\n\n- ", warnings)
		);
		textArea.setEditable(false);
		textArea.setLineWrap(true);
		textArea.setWrapStyleWord(true);
		textArea.setCaretPosition(0);

		JScrollPane scrollPane = new JScrollPane(textArea);
		scrollPane.setPreferredSize(WARNING_DIALOG_SIZE);

		String[] options = { "Generate anyway", "Cancel" };
		int choice = JOptionPane.showOptionDialog(
			parentFrame, scrollPane, WARNING_DIALOG_TITLE,
			JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
			null, options, options[1]
		);

		return choice == 0;
	}
}
