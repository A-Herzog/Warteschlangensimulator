/**
 * Copyright 2026 Alexander Herzog
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ui.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.Serializable;

import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextField;

import language.Language;
import mathtools.NumberTools;
import simulator.runmodel.RunDataClients;
import systemtools.BaseDialog;
import systemtools.MsgBox;
import tools.SetupData;
import ui.images.Images;
import ui.modeleditor.ModelElementBaseDialog;

/**
 * Dialog zur Konfiguration der maximal während einer Simulation zulässigen Anzahl an Kunden im System
 */
public class SystemInfoClientCountDialog extends BaseDialog {
	/**
	 * Serialisierungs-ID der Klasse
	 * @see Serializable
	 */
	private static final long serialVersionUID=8505501950609036314L;

	/**
	 * Eingabefeld für die maximal zulässige Anzahl an Kunden im System pro Thread
	 */
	private final JTextField maxClientsInSystemPerThread;

	/**
	 * Eingabefeld für die maximal zulässige Anzahl an Kunden im System (in Summe über alle Threads)
	 */
	private final JTextField maxClientsInSystemTotal;

	/**
	 * Konstruktor
	 * @param owner	Übergeordnetes Element
	 */
	public SystemInfoClientCountDialog(final Component owner) {
		super(owner,Language.tr("SystemInfo.Simulation.ClientCount.Title"));

		final SetupData setup=SetupData.getSetup();

		final JButton resetButton=addUserButton(Language.tr("SettingsDialog.Default"),Language.tr("SettingsDialog.Default.Hint"),Images.EDIT_UNDO.getIcon());

		/* GUI */
		final JPanel all=createGUI(null);
		all.setLayout(new BorderLayout());
		final JPanel content=new JPanel();
		all.add(content,BorderLayout.NORTH);
		content.setLayout(new BoxLayout(content,BoxLayout.PAGE_AXIS));

		Object[] data;

		/* Maximalanzahl pro Thread */
		data=ModelElementBaseDialog.getInputPanel(Language.tr("SystemInfo.Simulation.ClientCount.PerThread")+":",""+setup.maxClientsInSystemPerThread);
		content.add((JPanel)data[0]);
		maxClientsInSystemPerThread=(JTextField)data[1];
		maxClientsInSystemPerThread.addKeyListener(new KeyAdapter() {
			@Override public void keyReleased(KeyEvent e) {checkData(false);}
		});

		/* Maximalanzahl insgesamt */
		data=ModelElementBaseDialog.getInputPanel(Language.tr("SystemInfo.Simulation.ClientCount.Total")+":",""+setup.maxClientsInSystemTotal);
		content.add((JPanel)data[0]);
		maxClientsInSystemTotal=(JTextField)data[1];
		maxClientsInSystemTotal.addKeyListener(new KeyAdapter() {
			@Override public void keyReleased(KeyEvent e) {checkData(false);}
		});

		/* Reset-Button */
		resetButton.addActionListener(e->{
			maxClientsInSystemPerThread.setText(""+RunDataClients.DEFAULT_MAX_CLIENTS_IN_SYSTEM_MULTI_CORE);
			maxClientsInSystemTotal.setText(""+RunDataClients.DEFAULT_MAX_CLIENTS_IN_SYSTEM_SINGLE_CORE);
			checkData(false);
		});

		/* Dialog vorbereiten */
		setMinSizeRespectingScreensize(400,0);
		pack();
		setLocationRelativeTo(this.owner);
		setVisible(true);
	}

	/**
	 * Prüft, ob die eingegebenen Daten in Ordnung sind.
	 * @param showErrorMessage	Wird hier <code>true</code> übergeben, so wird eine Fehlermeldung ausgegeben, wenn die Daten nicht in Ordnung sind.
	 * @return	Gibt <code>true</code> zurück, wenn die Daten in Ordnung sind.
	 */
	private boolean checkData(final boolean showErrorMessage) {
		boolean ok=true;

		Long L;

		L=NumberTools.getPositiveLong(maxClientsInSystemPerThread,true);
		if (L==null) {
			ok=false;
			if (showErrorMessage) {
				MsgBox.error(this,Language.tr("SystemInfo.Simulation.ClientCount.PerThread.ErrorTitle"),Language.tr("SystemInfo.Simulation.ClientCount.PerThread.ErrorInfo"));
				return false;
			}
		}

		L=NumberTools.getPositiveLong(maxClientsInSystemTotal,true);
		if (L==null) {
			ok=false;
			if (showErrorMessage) {
				MsgBox.error(this,Language.tr("SystemInfo.Simulation.ClientCount.Total.ErrorTitle"),Language.tr("SystemInfo.Simulation.ClientCount.Total.ErrorInfo"));
				return false;
			}
		}

		return ok;
	}

	@Override
	protected boolean checkData() {
		return checkData(true);
	}

	@Override
	protected void storeData() {
		final SetupData setup=SetupData.getSetup();
		setup.maxClientsInSystemPerThread=NumberTools.getPositiveLong(maxClientsInSystemPerThread,true).intValue();
		setup.maxClientsInSystemTotal=NumberTools.getPositiveLong(maxClientsInSystemTotal,true).intValue();
		setup.saveSetup();
	}
}
