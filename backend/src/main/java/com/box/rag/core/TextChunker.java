package com.box.rag.core;


import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;

@Component
public class TextChunker {

    //分割文本
    public List<String> split(String text,int chunkSize,int overlap){

        List<String> splits = new ArrayList<>();
        int start = 0;
        int end;
        if (text == null || text.isBlank())return splits;

        //start>length 跳出
        while(start < text.length()){
            end = Math.min(start +chunkSize , text.length());
            //把裁切的内容放进list中
            splits.add(text.substring(start,end));

            if (end>=text.length()){
                break;
            }

            //下一个start从x+250个字符开始
            int nextStart = end - overlap;
            start = nextStart > start ? nextStart : end;
        }
        return splits;

    }

}
