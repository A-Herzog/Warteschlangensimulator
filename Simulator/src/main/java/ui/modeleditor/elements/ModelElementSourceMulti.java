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

import java.awt.Color;
import java.awt.Component;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.Icon;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import language.Language;
import mathtools.NumberTools;
import simulator.editmodel.EditModel;
import simulator.editmodel.FullTextSearch;
import simulator.runmodel.RunModelFixer;
import ui.images.Images;
import ui.modeleditor.ModelClientData;
import ui.modeleditor.ModelDataRenameListener;
import ui.modeleditor.ModelSequences;
import ui.modeleditor.ModelSurface;
import ui.modeleditor.ModelSurfacePanel;
import ui.modeleditor.coreelements.ModelElement;
import ui.modeleditor.coreelements.ModelElementBox;
import ui.modeleditor.coreelements.ModelElementEdgeOut;
import ui.modeleditor.coreelements.QuickFixNextElements;
import ui.modeleditor.descriptionbuilder.ModelDescriptionBuilder;
import ui.modeleditor.fastpaint.Shapes;

/**
 * Mehrfach-Kundenquelle
 * @author Alexander Herzog
 */
public class ModelElementSourceMulti extends ModelElementBox implements ElementWithNewClientNames, ModelElementEdgeOut, ModelDataRenameListener {
	/** Auslaufende Kante */
	private ModelElementEdge connection;

	/** ID der auslaufenden Kante (wird nur beim Laden und Clonen verwendet) */
	private int connectionId=-1;

	/**
	 * Kundenankünfte-Datensätze
	 * @see #getRecords()
	 */
	private final List<ModelElementSourceRecord> records;

	/**
	 * Modus wie mit den Teil-Ankunftsströmen umgegangen werden soll
	 * @see ModelElementSourceMulti.MultiSourceMode
	 */
	public enum MultiSourceMode {
		/** Modus: Alle Quellen gleichzeitig aktivieren */
		ALL(()->"All",()->new String[] {"All"}),
		/** Modus: Quellen reihum aktivieren */
		IN_TURN(()->"InTurn",()->new String[] {"InTurn"});

		/**
		 * Callback zur Ermittlung des primären XML-Namens für den Modus
		 */
		private final Supplier<String> getName;

		/**
		 * Callback zur Ermittlung aller XML-Namens für den Modus
		 */
		private final Supplier<String[]> getAllNames;

		/**
		 * Konstruktor des Enum
		 * @param getName	Callback zur Ermittlung des primären XML-Namens für den Modus
		 * @param getAllNames	Callback zur Ermittlung aller XML-Namens für den Modus
		 */
		MultiSourceMode(final Supplier<String> getName, final Supplier<String[]> getAllNames) {
			this.getName=getName;
			this.getAllNames=getAllNames;
		}

		/**
		 * Liefert den primären XML-Namen für den Modus.
		 * @return	Primärer XML-Namen für den Modus
		 */
		public String getName() {
			return getName.get();
		}

		/**
		 * Liefert zu einem XML-Namen der zugehörigen Modus (oder <code>ALL</code> als Fallback-Wert)
		 * @param name	XML-Name zu dem der Modus ermittelt werden soll
		 * @return	Modus zu dem XML-Namen
		 */
		public static MultiSourceMode byName(final String name) {
			for (MultiSourceMode mode: values()) for (String test: mode.getAllNames.get()) if (test.equalsIgnoreCase(name)) return mode;
			return ALL;
		}
	}

	/**
	 * Modus wie mit den Teil-Ankunftsströmen umgegangen werden soll
	 * @see MultiSourceMode
	 * @see #getMode()
	 * @see #setMode(MultiSourceMode)
	 */
	private MultiSourceMode multiSourceMode;

	/**
	 * Maximale Anzahl an Kunden, die die Quelle generieren soll
	 * @see #getMaxClientArrival()
	 * @see #setMaxClientArrival(long)
	 */
	private long maxClientArrival;

	/**
	 * Konstruktor der Klasse <code>ModelElementSource</code>
	 * @param model	Modell zu dem dieses Element gehören soll (kann später nicht mehr geändert werden)
	 * @param surface	Zeichenfläche zu dem dieses Element gehören soll (kann später nicht mehr geändert werden)
	 */
	public ModelElementSourceMulti(final EditModel model, final ModelSurface surface) {
		super(model,surface,Shapes.ShapeType.SHAPE_ARROW_RIGHT_DOUBLE);
		records=new ArrayList<>();
		multiSourceMode=MultiSourceMode.ALL;
		maxClientArrival=-1;
	}

	/**
	 * Icon, welches im "Element hinzufügen"-Dropdown-Menü angezeigt werden soll.
	 * @return	Icon für das Dropdown-Menü
	 */
	@Override
	public Icon getAddElementIcon() {
		return Images.MODELEDITOR_ELEMENT_SOURCE_MULTI.getIcon();
	}

	/**
	 * Tooltip für den "Element hinzufügen"-Dropdown-Menü-Eintrag.
	 * @return Tooltip für den "Element hinzufügen"-Dropdown-Menüeintrag
	 */
	@Override
	public String getToolTip() {
		return Language.tr("Surface.SourceMulti.Tooltip");
	}

	/**
	 * Liefert die Daten für die Kundenankünfte
	 * @return	Kundenankünfte-Datensätze
	 * @see #addRecord(ModelElementSourceRecord)
	 */
	public List<ModelElementSourceRecord> getRecords() {
		return records;
	}

	/**
	 * Liefert den Modus wie mit den Teil-Ankunftsströmen umgegangen werden soll.
	 * @return	Modus wie mit den Teil-Ankunftsströmen umgegangen werden soll
	 * @see MultiSourceMode
	 * @see #setMode(MultiSourceMode)
	 */
	public MultiSourceMode getMode() {
		return multiSourceMode;
	}

	/**
	 * Stellt den Modus wie mit den Teil-Ankunftsströmen umgegangen werden soll ein.
	 * @param multiSourceMode	Modus wie mit den Teil-Ankunftsströmen umgegangen werden soll
	 * @see MultiSourceMode
	 * @see #getMode()
	 */
	public void setMode(final MultiSourceMode multiSourceMode) {
		this.multiSourceMode=(multiSourceMode==null)?MultiSourceMode.ALL:multiSourceMode;
	}

	/**
	 * Liefert die maximale Anzahl an Kunden, die die Quelle generieren soll.
	 * @return	Maximale Anzahl an Kunden, die die Quelle generieren soll (-1 für nicht global begrenzt)
	 */
	public long getMaxClientArrival() {
		return (maxClientArrival<=0)?-1:maxClientArrival;
	}

	/**
	 * Stellt die maximale Anzahl an Kunden, die die Quelle generieren soll, ein.
	 * @param maxClientArrival	Maximale Anzahl an Kunden, die die Quelle generieren soll (-1 für nicht global begrenzt)
	 */
	public void setMaxClientArrival(final long maxClientArrival) {
		this.maxClientArrival=(maxClientArrival<=0)?-1:maxClientArrival;
	}

	/**
	 * Fügt einen Datensatz zur Liste der Datensätze hinzu
	 * (und stellt dabei auch den Change-Listener des Datensatzes korrekt ein).
	 * @param record	Hinzuzufügender Datensatz
	 * @see #getRecords()
	 */
	public void addRecord(final ModelElementSourceRecord record) {
		record.addChangeListener(()->fireChanged());
		records.add(record);
	}

	/**
	 * Überprüft, ob das Element mit dem angegebenen Element inhaltlich identisch ist.
	 * @param element	Element mit dem dieses Element verglichen werden soll.
	 * @return	Gibt <code>true</code> zurück, wenn die beiden Elemente identisch sind.
	 */
	@Override
	public boolean equalsModelElement(ModelElement element) {
		if (!super.equalsModelElement(element)) return false;
		if (!(element instanceof ModelElementSourceMulti)) return false;

		if (connection==null) {
			if (((ModelElementSourceMulti)element).connection!=null) return false;
		} else {
			if (((ModelElementSourceMulti)element).connection==null) return false;
			if (connection.getId()!=((ModelElementSourceMulti)element).connection.getId()) return false;
		}

		if (((ModelElementSourceMulti)element).records.size()!=records.size()) return false;
		for (int i=0;i<records.size();i++) if (!((ModelElementSourceMulti)element).records.get(i).equalsRecord(records.get(i))) return false;

		if (multiSourceMode!=((ModelElementSourceMulti)element).multiSourceMode) return false;
		if (maxClientArrival!=((ModelElementSourceMulti)element).maxClientArrival) return false;

		return true;
	}

	/**
	 * Überträgt die Einstellungen von dem angegebenen Element auf dieses.
	 * @param element	Element, von dem alle Einstellungen übernommen werden sollen
	 */
	@Override
	public void copyDataFrom(ModelElement element) {
		super.copyDataFrom(element);
		if (element instanceof ModelElementSourceMulti) {
			if (((ModelElementSourceMulti)element).connection!=null) connectionId=((ModelElementSourceMulti)element).connection.getId();
			records.clear();
			for (int i=0;i<((ModelElementSourceMulti)element).records.size();i++) {
				ModelElementSourceRecord record=((ModelElementSourceMulti)element).records.get(i).clone();
				record.addChangeListener(()->fireChanged());
				records.add(record);
			}
			multiSourceMode=((ModelElementSourceMulti)element).multiSourceMode;
			maxClientArrival=((ModelElementSourceMulti)element).maxClientArrival;
		}
	}

	/**
	 * Erstellt eine Kopie des Elements
	 * @param model	Modell zu dem das kopierte Element gehören soll.
	 * @param surface	Zeichenfläche zu der das kopierte Element gehören soll.
	 * @return	Kopiertes Element
	 */
	@Override
	public ModelElementSourceMulti clone(final EditModel model, final ModelSurface surface) {
		final ModelElementSourceMulti element=new ModelElementSourceMulti(model,surface);
		element.copyDataFrom(this);
		return element;
	}

	/**
	 * Optionale Initialisierungen nach dem Laden bzw. Clonen.
	 */
	@Override
	public void initAfterLoadOrClone() {
		super.initAfterLoadOrClone();

		ModelElement element;
		if (connectionId>=0) {
			element=surface.getById(connectionId);
			if (element instanceof ModelElementEdge) connection=(ModelElementEdge)element;
			connectionId=-1;
		}
	}

	/**
	 * Name des Elementtyps für die Anzeige im Kontextmenü
	 * @return	Name des Elementtyps
	 */
	@Override
	public String getContextMenuElementName() {
		if (connection==null) return Language.tr("Surface.SourceMulti.Name")+" - "+Language.tr("Surface.Source.NotConnected");
		return Language.tr("Surface.SourceMulti.Name");
	}

	/**
	 * Liefert die Bezeichnung des Typs des Elemente (zur Anzeige in der Element-Box)
	 * @return	Name des Typs
	 */
	@Override
	public String getTypeName() {
		return Language.tr("Surface.SourceMulti.Name");
	}

	/**
	 * Vorgabe-Hintergrundfarbe für die Box
	 * @see #getTypeDefaultBackgroundColor()
	 */
	private static final Color defaultBackgroundColor=new Color(180,255,180);

	/**
	 * Liefert die Vorgabe-Hintergrundfarbe für die Box
	 * @return	Vorgabe-Hintergrundfarbe für die Box
	 */
	@Override
	public Color getTypeDefaultBackgroundColor() {
		return defaultBackgroundColor;
	}

	/**
	 * Liefert ein <code>Runnable</code>-Objekt zurück, welches aufgerufen werden kann, wenn die Eigenschaften des Elements verändert werden sollen.
	 * @param owner	Übergeordnetes Fenster
	 * @param readOnly	Wird dieser Parameter auf <code>true</code> gesetzt, so wird die "Ok"-Schaltfläche deaktiviert
	 * @param clientData	Kundendaten-Objekt
	 * @param sequences	Fertigungspläne-Liste
	 * @return	<code>Runnable</code>-Objekt zur Einstellung der Eigenschaften oder <code>null</code>, wenn das Element keine Eigenschaften besitzt
	 */
	@Override
	public Runnable getProperties(final Component owner, final boolean readOnly, final ModelClientData clientData, final ModelSequences sequences) {
		return ()->{
			new ModelElementSourceMultiDialog(owner,ModelElementSourceMulti.this,readOnly,clientData);
		};
	}

	/**
	 * Fügt optionale Menüpunkte zu einem "Laufzeitstatistik hinzufügen"-Untermenü hinzu, welche
	 * es ermöglichen, zu dem aktuellen Element direkt passende Statistikdaten im Modell hinzuzufügen.
	 * @param parentMenu	Untermenü des Kontextmenüs, welches die Einträge aufnimmt
	 * @param addLongRunStatistics	Callback, das aufgerufen werden kann, wenn ein Eintrag hinzugefügt werden soll
	 */
	@Override
	protected void addLongRunStatisticsContextMenuItems(final JMenu parentMenu, final Consumer<String> addLongRunStatistics) {
		addLongRunStatisticsMenuItem(parentMenu,addLongRunStatistics,LongRunStatisticsType.NUMBER_OUT);
	}

	/**
	 * Fügt optionale Menüpunkte zu einem "Folgestation hinzufügen"-Untermenü hinzu, welche
	 * es ermöglichen, zu dem aktuellen Element passende Folgestationen hinzuzufügen.
	 * @param parentMenu	Untermenü des Kontextmenüs, welches die Einträge aufnimmt
	 * @param addNextStation	Callback, das aufgerufen werden kann, wenn ein Element zur Zeichenfläche hinzugefügt werden soll
	 */
	@Override
	protected void addNextStationContextMenuItems(final JMenu parentMenu, final Consumer<ModelElementBox> addNextStation) {
		NextStationHelper.nextStationsSource(this,parentMenu,addNextStation);
	}

	/**
	 * Fügt optional weitere Einträge zum Kontextmenü hinzu
	 * @param owner	Übergeordnetes Element
	 * @param popupMenu	Kontextmenü zu dem die Einträge hinzugefügt werden sollen
	 * @param surfacePanel	Zeichenfläche
	 * @param point	Punkt auf den geklickt wurde
	 * @param readOnly	Wird dieser Parameter auf <code>true</code> gesetzt, so können über das Kontextmenü keine Änderungen an dem Modell vorgenommen werden
	 */
	@Override
	protected void addContextMenuItems(final Component owner, final JPopupMenu popupMenu, final ModelSurfacePanel surfacePanel, final Point point, final boolean readOnly) {
		JMenuItem item;
		final Icon icon=Images.EDIT_EDGES_DELETE.getIcon();

		if (connection!=null) {
			popupMenu.add(item=new JMenuItem(Language.tr("Surface.PopupMenu.RemoveEdge")));
			item.addActionListener(e->surface.remove(connection));
			if (icon!=null) item.setIcon(icon);
			item.setEnabled(!readOnly);
			popupMenu.addSeparator();
		}
	}

	/**
	 * Benachrichtigt das Element, dass es aus der Surface-Liste ausgetragen wurde.
	 */
	@Override
	public void removeNotify() {
		if (connection!=null) surface.remove(connection);
	}

	/**
	 * Benachrichtigt das Element, dass ein mit ihm in Verbindung stehendes Element entfernt wurde.
	 */
	@Override
	public void removeConnectionNotify(final ModelElement element) {
		if (element==connection) {connection=null; fireChanged();}
	}

	/**
	 * Liefert den jeweiligen xml-Element-Namen für das Modell-Element
	 * @return	xml-Element-Namen, der diesem Modell-Element zugeordnet werden soll
	 */
	@Override
	public String[] getXMLNodeNames() {
		return Language.trAll("Surface.SourceMulti.XML.Root");
	}

	/**
	 * Speichert die Eigenschaften des Modell-Elements als Untereinträge eines xml-Knotens
	 * @param doc	Übergeordnetes xml-Dokument
	 * @param node	Übergeordneter xml-Knoten, in dessen Kindelementen die Daten des Objekts gespeichert werden sollen
	 */
	@Override
	protected void addPropertiesDataToXML(final Document doc, final Element node) {
		super.addPropertiesDataToXML(doc,node);
		Element sub;

		if (connection!=null) {
			node.appendChild(sub=doc.createElement(Language.trPrimary("Surface.XML.Connection")));
			sub.setAttribute(Language.trPrimary("Surface.XML.Connection.Element"),""+connection.getId());
			sub.setAttribute(Language.trPrimary("Surface.XML.Connection.Type"),Language.trPrimary("Surface.XML.Connection.Type.Out"));
		}

		for (ModelElementSourceRecord record: records) {
			node.appendChild(sub=doc.createElement(Language.trPrimary("Surface.SourceMulti.XML.Source")));
			record.saveToXML(doc,sub);
		}

		if (multiSourceMode!=MultiSourceMode.ALL) {
			node.appendChild(sub=doc.createElement(Language.trPrimary("Surface.SourceMulti.XML.Mode")));
			sub.setTextContent(multiSourceMode.getName());
		}

		if (maxClientArrival>0) {
			node.appendChild(sub=doc.createElement(Language.trPrimary("Surface.SourceMulti.XML.MaxClientArrival")));
			sub.setTextContent(""+maxClientArrival);
		}
	}

	/**
	 * Lädt eine einzelne Einstellung des Modell-Elements aus einem einzelnen xml-Element.
	 * @param name	Name des xml-Elements
	 * @param content	Inhalt des xml-Elements als Text
	 * @param node	xml-Element, aus dem das Datum geladen werden soll
	 * @return	Tritt ein Fehler auf, so wird die Fehlermeldung als String zurückgegeben. Im Erfolgsfall wird <code>null</code> zurückgegeben.
	 */
	@Override
	protected String loadProperty(final String name, final String content, final Element node) {
		String error=super.loadProperty(name,content,node);
		if (error!=null) return error;

		if (Language.trAll("Surface.XML.Connection",name) && Language.trAll("Surface.XML.Connection.Type.Out",Language.trAllAttribute("Surface.XML.Connection.Type", node))) {
			final String s=Language.trAllAttribute("Surface.XML.Connection.Element",node);
			if (!s.isEmpty()) {
				final Integer I=NumberTools.getNotNegativeInteger(s);
				if (I==null) return String.format(Language.tr("Surface.XML.AttributeSubError"),Language.trPrimary("Surface.XML.Connection.Element"),name,node.getParentNode().getNodeName());
				connectionId=I;
			}
			return null;
		}

		if (Language.trAll("Surface.SourceMulti.XML.Source",name)) {
			ModelElementSourceRecord record=new ModelElementSourceRecord(true,true,true);
			error=record.loadFromXML(node);
			if (error!=null) return error;
			record.addChangeListener(()->fireChanged());
			records.add(record);
			return null;
		}

		if (Language.trAll("Surface.SourceMulti.XML.Mode",name)) {
			multiSourceMode=MultiSourceMode.byName(content);
			return null;
		}

		if (Language.trAll("Surface.SourceMulti.XML.MaxClientArrival",name)) {
			final Long L=NumberTools.getPositiveLong(content);
			if (L==null) return String.format(Language.tr("Surface.XML.ElementSubError"),node.getNodeName(),node.getParentNode().getNodeName());
			maxClientArrival=L;
			return null;
		}

		return null;
	}

	/**
	 * Gibt an, ob das Element momentan eine (weitere) auslaufende Kante annehmen kann.
	 * @return	Gibt <code>true</code> zurück, wenn eine (weitere) auslaufende Kante angenommen werden kann.
	 */
	@Override
	public boolean canAddEdgeOut() {
		return connection==null;
	}

	/**
	 * Fügt eine auslaufende Kante hinzu.
	 * @param edge	Hinzuzufügende Kante
	 * @return	Gibt <code>true</code> zurück, wenn die auslaufende Kante hinzugefügt werden konnte.
	 */
	@Override
	public boolean addEdgeOut(ModelElementEdge edge) {
		if (connection!=null) return false;
		connection=edge;
		connectionId=-1;
		fireChanged();
		return true;
	}

	/**
	 * Auslaufende Kante
	 * @return	Auslaufende Kante
	 */
	@Override
	public ModelElementEdge getEdgeOut() {
		return connection;
	}

	@Override
	public String[] getNewClientTypes() {
		final List<String> list=new ArrayList<>();
		for (ModelElementSourceRecord record: records) {
			if (!record.isActive()) continue;
			final String name=record.getName();
			if (list.indexOf(name)<0) list.add(name);
		}
		return list.toArray(String[]::new);
	}

	@Override
	public String getHelpPageName() {
		return "ModelElementSourceMulti";
	}

	/**
	 * Erstellt eine Beschreibung für das aktuelle Element
	 * @param descriptionBuilder	Description-Builder, der die Beschreibungsdaten zusammenfasst
	 */
	@Override
	public void buildDescription(final ModelDescriptionBuilder descriptionBuilder) {
		super.buildDescription(descriptionBuilder);

		descriptionBuilder.addEdgeOut(getEdgeOut());

		for (ModelElementSourceRecord record: records) {
			record.buildDescriptionProperty(descriptionBuilder);
		}
	}

	@Override
	public void objectRenamed(String oldName, String newName, ModelDataRenameListener.RenameType type) {
		if (isRenameType(oldName,newName,type,ModelDataRenameListener.RenameType.RENAME_TYPE_SIGNAL)) {
			for (ModelElementSourceRecord record: records) record.signalRenamed(oldName,newName);
		}
	}

	@Override
	public boolean setReferenceEdges(List<ModelElementEdge> connectionsIn, List<ModelElementEdge> connectionsOut) {
		if (connectionsIn.size()>0) return false;
		if (connectionsOut.size()!=1) return false;

		this.connection=connectionsOut.get(0);

		return true;
	}

	@Override
	protected void addEdgeOutFixes(final List<RunModelFixer> fixer) {
		final int count=findEdgesTo(QuickFixNextElements.source,fixer);
		if (count==0) findEdgesTo(QuickFixNextElements.source2,fixer);
	}

	@Override
	public void search(final FullTextSearch searcher) {
		super.search(searcher);

		for (ModelElementSourceRecord record: records) record.search(searcher,this);
	}
}