package me.desht.modularrouters.legacy;

import cpw.mods.fml.relauncher.ReflectionHelper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.*;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public final class ClientGuide extends GuiScreen {
    private static final ResourceLocation PAGE=asset("book_colored"), OUTLINE=asset("book_greyscale"), GRID=asset("recipe_elements");
    private static final String[] CATEGORIES={"guidebook.categories.introduction","guidebook.categories.routers",
            "guiText.label.modules","guiText.label.upgrades","guidebook.words.augments","guiText.label.filters"};
    private static final int HOME=0,CATEGORY=1,ENTRY=2,SEARCH=3;
    private final GuiScreen back;
    private final RenderItem renderer=new RenderItem();
    private final List<List<Entry>> chapters=new ArrayList<List<Entry>>();
    private final List<Entry> matches=new ArrayList<Entry>();
    private final List<String> lines=new ArrayList<String>();
    private final List<Integer> textStarts=new ArrayList<Integer>();
    private final List<IRecipe> recipes=new ArrayList<IRecipe>();
    private final List<State> history=new ArrayList<State>();
    private GuiTextField field;
    private String query="";
    private int view=HOME,category,entry,page,left,top;
    private ItemStack hovered;

    private static ResourceLocation asset(String file) {return new ResourceLocation("modularrouters","textures/gui/"+file+".png");}
    private static final class Entry {
        final ItemStack icon,recipe; final String title,text; final Object[] args; final int chapter,index;
        Entry(int chapter,int index,ItemStack icon,ItemStack recipe,String title,String text,Object...args) {
            this.chapter=chapter;this.index=index;this.icon=icon;this.recipe=recipe;this.title=title;this.text=text;this.args=args;
        }
    }
    private static final class State {
        final int view,chapter,entry,page;final String query;
        State(ClientGuide g) {view=g.view;chapter=g.category;entry=g.entry;page=g.page;query=g.query;}
    }
    public static void open(ItemStack focus,GuiScreen parent) { Minecraft.getMinecraft().displayGuiScreen(new ClientGuide(focus,parent)); }
    private ClientGuide(ItemStack focus,GuiScreen parent) {
        back=parent;
        for(int i=0;i<CATEGORIES.length;i++) {
            chapters.add(new ArrayList<Entry>()); populate(i);
        }
        if(focus!=null) {
            for(List<Entry> chapter:chapters) for(Entry e:chapter) {
                if(e.chapter!=0 && e.icon.isItemEqual(focus)) {view=ENTRY;category=e.chapter;entry=e.index;return;}
            }
        }
    }
    private void add(int c,ItemStack icon,ItemStack recipe,String title,String text,Object...args) {
        List<Entry> entries=chapters.get(c); entries.add(new Entry(c,entries.size(),icon,recipe,title,text,args));
    }
    private void paragraph(int c,ItemStack icon,ItemStack recipe,String title,String key,Object...args) {
        add(c,icon,recipe,title==null?icon.getDisplayName():I18n.format(title),"guidebook.para."+key,args);
    }
    private void populate(int c) {
        ItemStack book=new ItemStack(Items.book),router=new ItemStack(ModularRouters.router);
        switch(c) {
            case 0: paragraph(c,router,null,"guidebook.words.overview","introText");return;
            case 1:
                paragraph(c,router,router,null,"routerText");
                paragraph(c,book,null,"guidebook.words.ecoMode","routerEcoMode",18,RouterConfig.configKey);return;
            case 2:
                paragraph(c,book,new ItemStack(ModularRouters.blankModule),"guidebook.words.overview","moduleOverview",18,RouterConfig.configKey);
                paragraph(c,new ItemStack(ModularRouters.blankModule),null,null,"blankModule"); variants(c,ModularRouters.module);return;
            case 3:
                paragraph(c,book,new ItemStack(ModularRouters.blankUpgrade),"guidebook.words.overview","upgradeOverview",8,5);
                paragraph(c,new ItemStack(ModularRouters.blankUpgrade),null,null,"blankUpgrade"); variants(c,ModularRouters.upgrade);return;
            case 4:
                paragraph(c,book,new ItemStack(ModularRouters.augmentCore),"guidebook.words.overview","augmentOverview");
                paragraph(c,new ItemStack(ModularRouters.augmentCore),null,null,"augmentCore"); variants(c,ModularRouters.augment);return;
            case 5: paragraph(c,book,null,"guidebook.words.overview","filterOverview",4);variants(c,ModularRouters.filter);
        }
    }
    private void variants(int c,RouterItem type) {
        List<ItemStack> sorted=new ArrayList<ItemStack>();
        for(int i=0;i<type.names.length;i++) sorted.add(new ItemStack(type,1,i));
        Collections.sort(sorted,new Comparator<ItemStack>() {
            public int compare(ItemStack a,ItemStack b) {return a.getDisplayName().compareToIgnoreCase(b.getDisplayName());}
        });
        for(ItemStack s:sorted) add(c,s,s,s.getDisplayName(),null);
    }
    private Entry activeEntry() {return chapters.get(category).get(entry);}
    @SuppressWarnings("unchecked")
    private void content() {
        lines.clear(); recipes.clear(); textStarts.clear(); textStarts.add(0);
        if(view!=ENTRY) return;
        Entry e=activeEntry();
        List<String> raw=new ArrayList<String>();
        if(e.text==null) RouterTooltips.usage(e.icon,raw);
        else raw.add(I18n.format(e.text,e.args));
        int chars=0, rows=0;
        for(String part:raw) for(String text:part.replace("\\n","\n").split("\n",-1)) {
            for(Object obj:fontRendererObj.listFormattedStringToWidth(text,115)) {
                String line=(String)obj;
                if(rows>=15 || (rows>0 && chars+line.length()>270)) {
                    textStarts.add(lines.size()); rows=0; chars=0;
                }
                lines.add(line); rows++; chars+=line.length()+1;
            }
        }
        if(e.recipe!=null) for(Object o:CraftingManager.getInstance().getRecipeList()) {
            IRecipe r=(IRecipe)o; ItemStack output=r.getRecipeOutput();
            if(output!=null && output.isItemEqual(e.recipe) && ingredients(r)!=null) recipes.add(r);
        }
    }
    private Object[] ingredients(IRecipe r) {
        if(r instanceof ShapedOreRecipe) return ((ShapedOreRecipe)r).getInput();
        if(r instanceof ShapelessOreRecipe) return ((ShapelessOreRecipe)r).getInput().toArray();
        if(r instanceof ShapedRecipes) return ((ShapedRecipes)r).recipeItems;
        if(r instanceof ShapelessRecipes) return ((ShapelessRecipes)r).recipeItems.toArray();
        return null;
    }
    private int textPages() {return textStarts.size();}
    private int pages() {
        if(view==ENTRY) return textPages()+recipes.size();
        if(view==SEARCH) return Math.max(1,(matches.size()+9)/10);
        if(view==CATEGORY) return (chapters.get(category).size()+10)/11;
        return 1;
    }
    private void search() {
        matches.clear();
        for(List<Entry> chapter:chapters) for(Entry e:chapter)
            if(e.title.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))) matches.add(e);
    }
    public void initGui() {
        left=(width-192)/2;top=(height-192)/2;content();
        Keyboard.enableRepeatEvents(view==SEARCH);
        field=null;
        if(view==SEARCH) {
            field=new GuiTextField(fontRendererObj,left+43,top+12,100,10);
            field.setMaxStringLength(95);field.setText(query);field.setFocused(true);
            search();
        }
        page=Math.max(0,Math.min(page,pages()-1));
        buttonList.clear();
        if(view!=HOME) buttonList.add(new BookButton(2,left+32,top,18,10));
        if(view!=SEARCH) buttonList.add(new BookButton(3,left+7,top+5,15,15));
        buttonList.add(new BookButton(0,left+38,top+160,18,10));
        buttonList.add(new BookButton(1,left+128,top+160,18,10));
    }
    public void onGuiClosed() {Keyboard.enableRepeatEvents(false);}
    private final class BookButton extends GuiButton {
        BookButton(int id,int x,int y,int w,int h){super(id,x,y,w,h,"");}
        public void drawButton(Minecraft game,int mx,int my) {
            visible=id>1 || (id==0?page>0:page+1<pages());
            if(!visible)return;
            boolean over=over(mx,my,xPosition,yPosition,width,height);
            game.getTextureManager().bindTexture(PAGE);GL11.glColor4f(1,1,1,1);
            int u=id==3?0:id==2?(over?70:94):over?47:24;
            int v=id==3?241:id==0?214:201;
            drawTexturedModalRect(xPosition,yPosition+(over?1:0),u,v,width,height);
        }
    }
    private static boolean over(int mx,int my,int x,int y,int w,int h){return mx>=x && mx<x+w && my>=y && my<y+h;}
    private void enter(int next,int chapter,int item) {
        history.add(new State(this));view=next;category=chapter;entry=item;page=0;initGui();
    }
    private void previous() {
        if(history.isEmpty()) {
            if(view==ENTRY){view=CATEGORY;page=entry/11;initGui();return;}
            if(view==CATEGORY){view=HOME;page=0;initGui();return;}
            mc.displayGuiScreen(back);return;
        }
        State s=history.remove(history.size()-1);
        view=s.view;category=s.chapter;entry=s.entry;page=s.page;query=s.query;initGui();
    }
    protected void actionPerformed(GuiButton b) {
        if(b.id==2) previous();
        else if(b.id==3) {query="";enter(SEARCH,category,entry);}
        else page=Math.max(0,Math.min(pages()-1,page+(b.id==0?-1:1)));
    }
    private Entry row(int mx,int my) {
        if(view!=CATEGORY && view!=SEARCH) return null;
        boolean s=view==SEARCH;int limit=s?10:11,dy=my-(top+(s?30:15));
        if(dy<0 || dy/13>=limit || dy%13>=10 || mx<left+37 || mx>=left+165)return null;
        List<Entry> list=s?matches:chapters.get(category);
        int idx=page*limit+dy/13;
        return idx<list.size()?list.get(idx):null;
    }
    private int homeIcon(int mx,int my) {
        for(int i=0;i<CATEGORIES.length;i++)
            if(over(mx,my,left+45+(i%4)*27,top+40+(i/4)*30,23,23)) return i;
        return -1;
    }
    protected void mouseClicked(int mx,int my,int button) {
        for(Object obj:buttonList) {
            GuiButton b=(GuiButton)obj;
            if(b.visible && button==0 && b.mousePressed(mc,mx,my)) { super.mouseClicked(mx,my,button);return; }
        }
        if(field!=null)field.mouseClicked(mx,my,button);
        if(button==0 && view==HOME) {
            int c=homeIcon(mx,my);if(c>=0)enter(CATEGORY,c,0);
        } else if(button==0 && (view==CATEGORY || view==SEARCH)) {
            Entry e=row(mx,my);if(e!=null)enter(ENTRY,e.chapter,e.index);
        } else if(button==1)previous();
    }
    protected void keyTyped(char c,int key) {
        if(key==Keyboard.KEY_ESCAPE) {mc.displayGuiScreen(back);return;}
        if(view==SEARCH && field!=null && field.isFocused()) {
            if(field.textboxKeyTyped(c,key)) {query=field.getText();search();page=0;}
            return;
        }
        if(key==mc.gameSettings.keyBindInventory.getKeyCode())mc.displayGuiScreen(back);
        else if(key==Keyboard.KEY_BACK)previous();
        else if(key==Keyboard.KEY_LEFT) page=Math.max(0,page-1);
        else if(key==Keyboard.KEY_RIGHT)page=Math.min(pages()-1,page+1);
    }
    public void updateScreen(){if(field!=null)field.updateCursorCounter();}
    public void handleMouseInput(){
        super.handleMouseInput();
        int wheel=Mouse.getEventDWheel(); if(wheel!=0)page=Math.max(0,Math.min(pages()-1,page+(wheel<0?1:-1)));
    }
    private ItemStack categoryIcon(int c) {
        switch(c) {
            case 0:return new ItemStack(Items.writable_book);
            case 1:return new ItemStack(ModularRouters.router);
            case 2:return new ItemStack(ModularRouters.blankModule);
            case 3:return new ItemStack(ModularRouters.blankUpgrade);
            case 4:return new ItemStack(ModularRouters.augmentCore);
            default:return new ItemStack(ModularRouters.filter);
        }
    }
    public void drawScreen(int mx,int my,float partial) {
        GL11.glDisable(GL11.GL_LIGHTING);GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1,1,1,1);mc.getTextureManager().bindTexture(PAGE);drawTexturedModalRect(left,top,0,0,192,192);
        mc.getTextureManager().bindTexture(OUTLINE);GL11.glColor4f(0,1,1,1);drawTexturedModalRect(left,top,0,0,192,192);GL11.glColor4f(1,1,1,1);
        hovered=null;
        String heading=view==HOME?"Modular Routers Guide":view==ENTRY?activeEntry().title:view==SEARCH?I18n.format("guidebook.search"):I18n.format(CATEGORIES[category]);
        drawCenteredString(fontRendererObj,heading,left+96,top-10,0xffffff);
        if(view==HOME) {
            center(I18n.format("item.GuideBook.name"),left+97,top+15);
            for(int i=0;i<CATEGORIES.length;i++)scaled(categoryIcon(i),left+45+(i%4)*27,top+40+(i/4)*30,1.5f);
        } else if(view==CATEGORY || view==SEARCH) {
            if(field!=null)field.drawTextBox();
            int limit=view==SEARCH?10:11;
            List<Entry> values=view==SEARCH?matches:chapters.get(category);
            for(int i=0;i<limit && page*limit+i<values.size();i++) {
                int ex=left+37,ey=top+(view==SEARCH?30:15)+13*i;
                Entry e=values.get(page*limit+i); boolean hot=over(mx,my,ex,ey,128,10);
                String label=e.title;
                if(fontRendererObj.getStringWidth(label)>112)label=fontRendererObj.trimStringToWidth(label,103)+"...";
                scaled(e.icon,ex+2,ey,.5f);
                if(hot)fontRendererObj.drawString(label,ex+12,ey+1,0xcecece);
                fontRendererObj.drawString(label,ex+12,ey,hot?0x423ebc:0x000000);
            }
        } else if(page<textPages()) {
            int first=textStarts.get(page), last=page+1<textPages()?textStarts.get(page+1):lines.size();
            for(int i=first;i<last;i++)fontRendererObj.drawString(lines.get(i),left+39,top+12+(i-first)*10,0);
        } else drawRecipe(recipes.get(page-textPages()),mx,my);
        center((page+1)+"/"+pages(),left+96,top+160);
        super.drawScreen(mx,my,partial);
        int hc=view==HOME?homeIcon(mx,my):-1;
        if(hc>=0)drawHoveringText(Collections.singletonList(I18n.format(CATEGORIES[hc])),mx,my,fontRendererObj);
        else if(hovered!=null)renderToolTip(hovered,mx,my);
        else if(view!=SEARCH && over(mx,my,left+7,top+5,15,15))drawHoveringText(Collections.singletonList(I18n.format("guidebook.search")),mx,my,fontRendererObj);
        else if(view==SEARCH && isShiftKeyDown() && row(mx,my)!=null)drawHoveringText(Collections.singletonList(I18n.format(CATEGORIES[row(mx,my).chapter])),mx,my,fontRendererObj);
    }
    private void center(String text,int x,int y){fontRendererObj.drawString(text,x-fontRendererObj.getStringWidth(text)/2,y,0);}
    private void scaled(ItemStack s,int x,int y,float scale) {
        GL11.glPushMatrix();GL11.glTranslatef(x,y,0);GL11.glScalef(scale,scale,1);
        RenderHelper.enableGUIStandardItemLighting(); renderer.renderItemAndEffectIntoGUI(fontRendererObj,mc.getTextureManager(),s,0,0);
        RenderHelper.disableStandardItemLighting();GL11.glPopMatrix();GL11.glColor4f(1,1,1,1);
    }
    private void drawRecipe(IRecipe r,int mx,int my) {
        Object[] input=ingredients(r);int columns=3;
        boolean shaped=r instanceof ShapedOreRecipe || r instanceof ShapedRecipes;
        if(r instanceof ShapedOreRecipe)columns=ReflectionHelper.<Integer,ShapedOreRecipe>getPrivateValue(ShapedOreRecipe.class,(ShapedOreRecipe)r,"width");
        else if(r instanceof ShapedRecipes)columns=((ShapedRecipes)r).recipeWidth;
        center(I18n.format(shaped?"guidebook.recipe.shaped":"guidebook.recipe.shapeless"),left+96,top+12);
        mc.getTextureManager().bindTexture(GRID);GL11.glColor4f(1,1,1,1);drawTexturedModalRect(left+42,top+53,0,48,102,56);
        for(int i=0;i<9;i++) {
            int col=i%3,row=i/3,n=row*columns+col;
            if(col>=columns || n>=input.length)continue;
            Object o=input[n]; if(o instanceof List && !((List)o).isEmpty())o=((List)o).get((int)(Minecraft.getSystemTime()/1000%((List)o).size()));
            if(o instanceof ItemStack){ItemStack stack=((ItemStack)o).copy();if(stack.getItemDamage()==32767)stack.setItemDamage(0);drawStack(stack,left+44+col*18,top+55+row*18,mx,my);}
        }
        drawStack(r.getRecipeOutput(),left+122,top+74,mx,my);
    }
    private void drawStack(ItemStack s,int x,int y,int mx,int my) {
        scaled(s,x,y,1); renderer.renderItemOverlayIntoGUI(fontRendererObj,mc.getTextureManager(),s,x,y);
        if(over(mx,my,x,y,16,16))hovered=s;
    }
    public boolean doesGuiPauseGame(){return false;}
}
