/**
 * Copyright 2020 Alexander Herzog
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
package ui.modeleditor.elements;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

import language.Language;
import mathtools.NumberTools;
import simulator.editmodel.EditModel;
import simulator.simparser.ExpressionMultiEval;
import systemtools.MsgBox;
import ui.modeleditor.ModelElementBaseDialog;
import ui.modeleditor.ModelSurface;
import ui.quickaccess.JPlaceholderTextField;

/**
 * Bietet ein Editor-Panel an, in dem die Namen der Kundentypen,
 * die beim Verlassen des Elements eingestellt werden sollen,
 * angegeben werden können.
 * @author Alexander Herzog
 * @see ModelElementDecideDialog
 * @see ModelElementDuplicateDialog
 */
public class NewClientTypesPanel extends JPanel {
	/**
	 * Serialisierungs-ID der Klasse
	 * @see Serializable
	 */
	private static final long serialVersionUID = -7672837912637436515L;

	/**
	 * Editor-Modell (für Expression-Builder für Bedingungen)
	 */
	private final EditModel model;

	/**
	 * Liste der Namens-Eingabefelder
	 */
	private final List<JTextField> nameEdit;

	/**
	 * Liste der Bedingungs-Eingabefelder
	 */
	private List<JPlaceholderTextField> conditionEdit;

	/**
	 * Konstruktor der Klasse
	 * @param model	Editor-Modell (für Expression-Builder für Bedingungen); darf <code>null</code> sein, wenn keine Bedingungen angegeben werden sollen.
	 * @param surface	Editor-Oberfläche (für Expression-Builder für Bedingungen); darf <code>null</code> sein, wenn keine Bedingungen angegeben werden sollen.
	 * @param newClientTypeNames	Liste der bisherigen Kundentypennamen. Die Länge der Liste bestimmt gleichzeitig, wie viele Felder vorgesehen werden sollen.
	 * @param conditions	Liste der Bedingungen, die für die jeweilige auslaufende Kante gelten sollen. (Ist der Wert <code>null</code>, so werden keine Eingabefelder für die Bedingungen angezeigt.)
	 * @param readOnly	Nur-Lese-Status
	 */
	public NewClientTypesPanel(final EditModel model, final ModelSurface surface, final List<String> newClientTypeNames, final List<String> conditions, final boolean readOnly) {
		super();

		this.model=model;

		setLayout(new BorderLayout());
		JPanel content=new JPanel(new GridLayout((newClientTypeNames==null)?1:newClientTypeNames.size(),1));
		add(content,BorderLayout.NORTH);

		JLabel label;

		nameEdit=new ArrayList<>();
		conditionEdit=new ArrayList<>();
		if (newClientTypeNames!=null) for (int i=0;i<newClientTypeNames.size();i++) {
			final JPanel line=new JPanel(new FlowLayout(FlowLayout.LEFT));
			content.add(line);

			/* Auslaufende Kante */
			line.add(label=new JLabel(String.format(Language.tr("NewClientTypeEdit.Edge")+":",i+1)));

			/* Neuer Kundentypname */
			final String value=(newClientTypeNames.get(i)==null)?"":newClientTypeNames.get(i).trim();
			final JPlaceholderTextField field=new JPlaceholderTextField(value);
			field.setColumns(20);
			field.setEnabled(!readOnly);
			label.setLabelFor(field);
			field.setPlaceholder(Language.tr("NewClientTypeEdit.InfoShort"));
			field.setToolTipText(Language.tr("NewClientTypeEdit.Info"));
			line.add(field);
			nameEdit.add(field);

			if (conditions!=null) {
				/* Bedingung */
				final String condition=(conditions.get(i)==null)?"":conditions.get(i).trim();
				final JPlaceholderTextField conditionField=new JPlaceholderTextField(condition);
				conditionField.setColumns(20);
				conditionField.setEnabled(!readOnly);
				label.setLabelFor(conditionField);
				conditionField.setPlaceholder(Language.tr("NewClientTypeEdit.Condition.Placeholder"));
				conditionField.addKeyListener(new KeyAdapter() {
					@Override public void keyReleased(final KeyEvent e) {checkConditions();}
				});
				line.add(conditionField);
				conditionEdit.add(conditionField);
				/* Expression-Builder-Button */
				final JButton expressionEditButton=ModelElementBaseDialog.getExpressionEditButton(this,conditionField,true,true,model,surface);
				line.add(expressionEditButton);
			}
		}
	}

	/**
	 * Konstruktor der Klasse
	 * @param newClientTypeNames	Liste der bisherigen Kundentypennamen. Die Länge der Liste bestimmt gleichzeitig, wie viele Felder vorgesehen werden sollen.
	 * @param readOnly	Nur-Lese-Status
	 */
	public NewClientTypesPanel(final List<String> newClientTypeNames, final boolean readOnly) {
		this(null,null,newClientTypeNames,null,readOnly);
	}

	/**
	 * Prüft die Bedingungen.
	 * @return	Gibt <code>true</code> zurück, wenn alle Bedingungen in Ordnung sind.
	 */
	private boolean checkConditions() {
		if (conditionEdit==null) return true;

		boolean ok=true;
		for (int i=0;i<conditionEdit.size();i++) {
			final JTextField field=conditionEdit.get(i);
			final String condition=field.getText();
			if (condition==null || condition.isBlank()) {
				field.setBackground(NumberTools.getTextFieldDefaultBackground());
				continue;
			}
			final int error=ExpressionMultiEval.check(condition,model.surface.getMainSurfaceVariableNames(model.getModelVariableNames(),false),model.userFunctions);
			if (error>=0) {
				field.setBackground(Color.RED);
				ok=false;
			} else {
				field.setBackground(NumberTools.getTextFieldDefaultBackground());
			}
		}
		return ok;
	}

	/**
	 * Liefert die Nutzereinstellungen zu den Kundentypnamen zurück.
	 * @return	Neue Liste mit den neuen Kundentypnamen
	 */
	public List<String> getNewClientTypeNames() {
		return nameEdit.stream().map(edit->edit.getText().trim()).collect(Collectors.toList());
	}

	/**
	 * Prüft die Bedingungen und gibt ggf. eine Fehlermeldung aus.
	 * @return	Gibt <code>true</code> zurück, wenn alle Bedingungen korrekt sind.
	 */
	public boolean checkData() {
		if (conditionEdit==null) return true;

		if (!checkConditions()) {
			MsgBox.error(this,Language.tr("NewClientTypeEdit.Condition.ErrorTitle"),Language.tr("NewClientTypeEdit.Condition.ErrorInfo"));
			return false;
		}

		return true;
	}

	/**
	 * Liefert die Nutzereinstellungen zu den Bedingungen zurück.
	 * @return	Liste mit den Bedingungen. (Ist der Wert <code>null</code>, so wurde die Anzeige von Bedingungen-Eingabefeldern im Konstruktor deaktiviert.)
	 */
	public List<String> getConditions() {
		if (conditionEdit==null) return null;
		return conditionEdit.stream().map(edit->edit.getText()).collect(Collectors.toList());
	}
}
