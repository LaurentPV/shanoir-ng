#!/bin/bash

NC='\033[0m'
RED='\033[0;31m'
GREEN='\033[0;32m'
LGREEN='\033[0;92m'
YELLOW='\033[0;33m'
newCount=0
updatedCount=0
errorCount=0

if [ "$1" ]; then 
    dir=$1; 
else 
    dir='../../'
fi

# Prints a line without trailing spaces (they are rejected by checkstyle)
print_trimmed () {
    echo "${1%"${1##*[![:space:]]}"}"
}

# Replaces the previous license header by the new one in the given file. Trailing spaces are
# ignored to find the previous header, the line endings (LF or CRLF) of the file are kept.
# Prints "current" (nothing to do), "updated" or "unknown" (none of the two headers found).
update_header () {
    perl -e '
        use strict;
        use warnings;
        sub slurp { open(my $in, "<:raw", $_[0]) or die "$_[0]: $!\n"; local $/; my $text = <$in>; close($in); return defined $text ? $text : ""; }
        sub lines { my $text = slurp($_[0]); $text =~ s/\s+\z//; return split(/\r?\n/, $text); }
        sub pattern { return join("[ \\t]*\\r?\\n", map { quotemeta } @_); }
        my ($file, $newFile, $previousFile) = @ARGV;
        my @new = lines($newFile);
        my ($newPattern, $previousPattern) = (pattern(@new), pattern(lines($previousFile)));
        my $content = slurp($file);
        if ($content =~ /$newPattern/) { print "current"; exit; }
        if ($content !~ /$previousPattern/) { print "unknown"; exit; }
        my ($start, $end) = ($-[0], $+[0]);
        my $eol = substr($content, $start, $end - $start) =~ /\r\n/ ? "\r\n" : "\n";
        substr($content, $start, $end - $start) = join($eol, @new);
        open(my $out, ">:raw", $file) or die "$file: $!\n";
        print $out $content;
        close($out) or die "$file: $!\n";
        print "updated";
    ' "$1" var/commented_tmp var/previous_commented_tmp
}

build_commented_header () {
    rm -f var/commented_tmp
    rm -f var/previous_commented_tmp
    if [ -n "$2" ]; then 
        echo "$2" >> var/commented_tmp
        echo "$2" >> var/previous_commented_tmp
    fi
    while IFS="" read -r p || [ -n "$p" ]; do
        print_trimmed "$1$p" >> var/commented_tmp
    done < license-header
    while IFS="" read -r p || [ -n "$p" ]; do
        print_trimmed "$1$p" >> var/previous_commented_tmp
    done < var/previous-license-header
    if [ -n "$3" ]; then 
        echo "$3" >> var/commented_tmp
        echo "$3" >> var/previous_commented_tmp 
    fi
    echo -e "" >> var/commented_tmp
    echo -e "" >> var/previous_commented_tmp 
}

add_header_to () {
    for arg in "$@"; do
        echo -n "searching for $arg ..."
        files=$(find $dir -name "$arg" -not -path "*/node_modules/*" -not -path "*/dist/*" -not -path "*/target/*" -not -path "*/bin/*" -not -path "*/webapp/*" -not -path "*/mnt-dist/*" -not -path "*/.mvn/*" -not -path "*/src/assets/*")
        echo ' [DONE]'
        for file in $files; do
            echo -ne "$file ..."
            if ! headerStatus=$(update_header "$file"); then
                echo -e "${RED} [ERROR]${NC}"
                errorCount=$(($errorCount+1))
            elif [ "$headerStatus" = "current" ]; then
                echo -e "${YELLOW} [ALREADY UP-TO-DATE]${NC}"
            elif [ "$headerStatus" = "updated" ]; then
                echo -e "${GREEN} [LICENSE UPDATED]${NC}"
                updatedCount=$(($updatedCount+1))
            elif grep -q Copyright $file; then
                echo -e "${RED}$file ... [UNKNOWN LICENSE]${NC}"  
            else
                xmlLine="$(grep -ni "<?xml" "$file" | cut -d : -f 1)"
                if [ "${file##*.}" = "xml" ] && [ ! -z $xmlLine ] && [ $xmlLine -gt "0" ]; then
                    tail -n +$xmlLine $file | head -n 1 >> $file.new \
                    && echo "" >> $file.new \
                    && cat var/commented_tmp >> $file.new \
                    && tail -n +$(($xmlLine+1)) $file >> $file.new \
                    && mv $file.new $file
                else
                    cat var/commented_tmp $file > $file.new && mv $file.new $file
                fi
                echo -e "${LGREEN} [SHANOIR LICENSE ADDED]${NC}"
                newCount=$(($newCount+1))
            fi
        done
    done
}


build_commented_header " * " "/**" " */"
# java-header is the reference used by checkstyle, it has to stay in sync with the java files
add_header_to "*.java" "*.ts" "*.js" "java-header"

build_commented_header "# "
add_header_to "*.yml" "*.yaml" "*.properties" "Dockerfile" "*.sh"

build_commented_header "-- "
add_header_to "*.sql"

build_commented_header "" "<!--" "-->"
add_header_to "*.html" "*.xml"

build_commented_header ":: "
add_header_to "*.bat"

echo -e "\n$newCount license headers added, $updatedCount updated, $errorCount errors"
rm -f var/commented_tmp
rm -f var/previous_commented_tmp
# The previous header is still needed if some files have not been processed
if [ -z "$1" ] && [ "$errorCount" -eq 0 ]; then
    cp -f ./license-header ./var/previous-license-header
fi
