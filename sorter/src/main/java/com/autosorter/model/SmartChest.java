package com.autosorter.model;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.Optional;

public class SmartChest{
    private final Chest singleChest;
    private final DoubleChest doubleChest;

    public SmartChest(InventoryHolder holder){
        var newHolder = holder.getInventory().getHolder();
        if(newHolder instanceof DoubleChest db){
            this.doubleChest = db;
            this.singleChest = null;
        }
        else if(newHolder instanceof Chest chest){
            this.doubleChest = null;
            this.singleChest = chest;
        }
        else {
            throw new IllegalArgumentException("Holder must be a Chest or DoubleChest");
        }
    }

    public static Optional<SmartChest> from(Block block){
        if(block == null){
            return Optional.empty();
        }
        // Check if the block is an InventoryHolder
        var state = block.getState();
        if(!(state instanceof InventoryHolder tempHolder)){
            return Optional.empty();
        }
        return from(tempHolder);
    }

    public static Optional<SmartChest> from(InventoryHolder holder){
        if(holder == null){
            return Optional.empty();
        }
        // Check if the holder is an InventoryHolder
        var newHolder = holder.getInventory().getHolder();
        if(!(newHolder instanceof DoubleChest || newHolder instanceof Chest)){
            return Optional.empty();
        }
        var chest = new SmartChest(holder);
        return Optional.of(chest);
    }

    public Inventory getInventory(){
        return this.doubleChest != null ? this.doubleChest.getInventory() : this.singleChest.getInventory();
    }

    public Location getLocation(){
        return this.doubleChest != null ? this.doubleChest.getLocation() : this.singleChest.getLocation();

//        if(this.doubleChest != null){
//            doubleChest.getLocation()
//            Chest right = (Chest) doubleChest.getRightSide();
//            // Always use the right side location for consistency
//            assert right != null;
//            return right.getLocation();
//        }
//        return this.singleChest.getLocation();
    }

    public boolean isDouble(){
        return this.doubleChest != null;
    }

    @Override
    public boolean equals(Object o){
        if(this == o)
            return true;
        if(!(o instanceof SmartChest that))
            return false;
        return this.getLocation().equals(that.getLocation());
    }

    @Override
    public int hashCode(){
        return Objects.hash(this.getLocation());
    }

    public Chest getRightHalf(){
        if(this.doubleChest != null){
            return (Chest) this.doubleChest.getRightSide();
        }
        return null;
    }

    public Chest getLeftHalf(){
        if(this.doubleChest != null){
            return (Chest) this.doubleChest.getLeftSide();
        }
        return null;
    }

    public boolean canReceiveItem(ItemStack itemToTransfer){
        int firstEmpty = getInventory().firstEmpty();
        if(firstEmpty >= 0){
            return true; // Chest has space
        }
        var contents = getInventory().getContents();
        for(ItemStack itemInChest : contents){

            if(itemInChest != null && itemInChest.isSimilar(itemToTransfer)
               && itemInChest.getAmount() < itemInChest.getMaxStackSize()){
                return true; // Chest has space for this material
            }
        }
        return false; // No space for this material
    }

}
